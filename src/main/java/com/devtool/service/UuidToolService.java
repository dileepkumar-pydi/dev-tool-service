package com.devtool.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;

@Service
public class UuidToolService {

	public Map<String, List<String>> supportedTools() {
		Map<String, List<String>> tools = new LinkedHashMap<>();
		tools.put("uuidTools", List.of("Generate UUID", "Validate UUID", "Remove Hyphens", "Batch UUID Generator"));
		return tools;
	}

	public String generate() {
		return UUID.randomUUID().toString();
	}

	public List<String> generateBatch(int count) {
		if (count < 1 || count > 1000) {
			throw new IllegalArgumentException("Choose between 1 and 1,000 UUIDs.");
		}
		return Stream.generate(this::generate).limit(count).toList();
	}

	public String normalize(String value) {
		String input = safeValue(value).trim();
		if (input.matches("[0-9a-fA-F]{32}")) {
			input = input.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5");
		}
		if (!input.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")) {
			throw new IllegalArgumentException("Invalid UUID value.");
		}
		return UUID.fromString(input).toString();
	}

	public boolean isValid(String value) {
		try {
			normalize(value);
			return true;
		} catch (IllegalArgumentException ex) {
			return false;
		}
	}

	public String removeHyphens(String value) {
		return normalize(value).replace("-", "");
	}

	private String safeValue(String value) {
		return value == null ? "" : value;
	}
}
