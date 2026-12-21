package com.devtool.service;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;

import com.devtool.dto.CronOccurrence;
import com.devtool.dto.CronPreviewRequest;

@Service
public class CronPreviewService {
	public List<CronOccurrence> preview(CronPreviewRequest request) {
		if (request.count() < 1 || request.count() > 50) {
			throw new IllegalArgumentException("Choose between 1 and 50 runs.");
		}
		if (request.expression() == null || request.expression().length() > 256) {
			throw new IllegalArgumentException("Enter a Spring cron expression up to 256 characters.");
		}
		CronExpression cron = CronExpression.parse(request.expression().trim());
		ZoneId zone;
		try {
			zone = ZoneId.of(request.zoneId() == null ? "UTC" : request.zoneId().trim());
		} catch (DateTimeException ex) {
			throw new IllegalArgumentException("Use a time zone such as UTC or Asia/Kolkata.", ex);
		}
		try {
			ZonedDateTime time = startTime(request.start(), zone);
			List<CronOccurrence> runs = new ArrayList<>();
			for (int i = 0; i < request.count(); i++) {
				time = cron.next(time);
				if (time == null) break;
				runs.add(new CronOccurrence(time.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
						time.toInstant().toString()));
			}
			if (runs.isEmpty()) throw new IllegalArgumentException("Spring found no future run for this schedule.");
			return runs;
		} catch (DateTimeException ex) {
			throw new IllegalArgumentException("Use a valid local start date and time.", ex);
		}
	}

	private ZonedDateTime startTime(String start, ZoneId zone) {
		if (start == null || start.isBlank()) return ZonedDateTime.now(zone);
		LocalDateTime local = LocalDateTime.parse(start);
		if (zone.getRules().getValidOffsets(local).size() != 1) {
			throw new IllegalArgumentException("Start time falls in a clock change. Choose an unambiguous local time.");
		}
		return local.atZone(zone);
	}
}
