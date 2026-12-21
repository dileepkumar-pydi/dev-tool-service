package com.devtool.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.devtool.dto.CronPreviewRequest;
import com.devtool.service.CronPreviewService;
import com.devtool.dto.JavaRecordRequest;
import com.devtool.service.ApiResponseFactory;
import com.devtool.service.JavaRecordService;
import com.fasterxml.jackson.databind.ObjectMapper;

class JavaToolControllerTest {
	private final ObjectMapper mapper = new ObjectMapper();
	private final org.springframework.test.web.servlet.MockMvc mvc = MockMvcBuilders.standaloneSetup(
				new JavaToolController(new JavaRecordService(mapper), new CronPreviewService(), new ApiResponseFactory())).build();

	@Test
	void previewsWeekdaysInLocalTimeAndUtc() throws Exception {
		var request = new CronPreviewRequest("0 0 9 * * MON-FRI", "Asia/Kolkata", "2026-12-18T09:00", 2);
		mvc.perform(post("/api/java/cron").contentType("application/json").content(mapper.writeValueAsBytes(request)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data[0].local").value("2026-12-21T09:00:00+05:30"))
				.andExpect(jsonPath("$.data[1].utc").value("2026-12-22T03:30:00Z"));
	}

	@Test
	void rejectsInvalidSchedulesZonesCountsAndAmbiguousTimes() throws Exception {
		for (var request : new CronPreviewRequest[] {
				new CronPreviewRequest("* * * * *", "UTC", "", 5),
				new CronPreviewRequest("@daily", "Unknown", "", 5),
				new CronPreviewRequest("@daily", "UTC", "", 51),
				new CronPreviewRequest("@daily", "America/New_York", "2026-11-01T01:15", 2),
				new CronPreviewRequest("@daily", "America/New_York", "2026-03-08T02:15", 2) }) {
			mvc.perform(post("/api/java/cron").contentType("application/json").content(mapper.writeValueAsBytes(request)))
					.andExpect(status().isBadRequest());
		}
	}

	@Test
	void returnsSourceOrValidationErrorInApiEnvelope() throws Exception {
		mvc.perform(post("/api/java/record").contentType("application/json")
				.content(mapper.writeValueAsBytes(new JavaRecordRequest("{\"id\":1}", "OrderDto"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.result").value(containsString("public record OrderDto(")))
				.andExpect(jsonPath("$.data.result").value(containsString("Integer id")));
		mvc.perform(post("/api/java/record").contentType("application/json")
				.content(mapper.writeValueAsBytes(new JavaRecordRequest("[]", "OrderDto"))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status.description").value(containsString("JSON object")));
	}
}
