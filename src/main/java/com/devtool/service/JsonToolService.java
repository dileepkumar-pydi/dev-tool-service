package com.devtool.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.io.JsonStringEncoder;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.cfg.JsonNodeFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

@Service
public class JsonToolService {

	private final ObjectMapper objectMapper;
	private final ObjectMapper yamlMapper;

	public JsonToolService(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper.copy().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
				DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS, DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);
		this.yamlMapper = new ObjectMapper(new YAMLFactory()).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
				DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);
	}

	public Map<String, List<String>> supportedTools() {
		Map<String, List<String>> tools = new LinkedHashMap<>();
		tools.put("jsonTools", List.of("JSON Format", "JSON Minify", "JSON Validate", "JSON to YAML", "YAML to JSON",
				"JSON Escape", "JSON Unescape", "JSON Path Query", "Sort JSON Keys", "JSON to JSON Lines", "JSON Lines to JSON"));
		return tools;
	}

	public String formatJson(String json) {
		return writePretty(readJsonNode(json));
	}

	public String minifyJson(String json) {
		return writeCompact(readJsonNode(json));
	}

	public String sortKeys(String json) {
		try {
			return objectMapper.writerWithDefaultPrettyPrinter().with(JsonNodeFeature.WRITE_PROPERTIES_SORTED)
					.writeValueAsString(readJsonNode(json));
		} catch (JsonProcessingException ex) {
			throw new IllegalArgumentException("Unable to sort JSON keys.", ex);
		}
	}

	public String toJsonLines(String json) {
		JsonNode array = readJsonNode(json);
		if (!array.isArray()) {
			throw new IllegalArgumentException("Enter a JSON array to convert to JSON Lines.");
		}
		StringJoiner lines = new StringJoiner("\n");
		array.forEach(item -> lines.add(writeCompact(item)));
		return lines.toString();
	}

	public String fromJsonLines(String input) {
		ArrayNode array = objectMapper.createArrayNode();
		if (input == null) {
			throw new IllegalArgumentException("JSON Lines input is required.");
		}
		var lines = input.lines().iterator();
		int lineNumber = 0;
		while (lines.hasNext()) {
			lineNumber++;
			try {
				array.add(readJsonNode(lines.next()));
			} catch (IllegalArgumentException ex) {
				throw new IllegalArgumentException("Invalid JSON on line " + lineNumber + ". Enter one value per line.", ex);
			}
		}
		return writePretty(array);
	}

	public boolean isValidJson(String json) {
		try {
			readJsonNode(json);
			return true;
		} catch (IllegalArgumentException ex) {
			return false;
		}
	}

	public String jsonToYaml(String json) {
		JsonNode node = readJsonNode(json);
		try {
			return yamlMapper.writeValueAsString(node);
		} catch (JsonProcessingException ex) {
			throw new IllegalArgumentException("Unable to convert JSON to YAML.", ex);
		}
	}

	public String yamlToJson(String yaml) {
		try {
			JsonNode node = yamlMapper.readTree(safeValue(yaml));
			if (node.isMissingNode()) {
				throw new IllegalArgumentException("Enter a YAML document.");
			}
			return writePretty(node);
		} catch (JsonProcessingException ex) {
			throw new IllegalArgumentException("Invalid YAML input.", ex);
		}
	}

	public String escapeJson(String value) {
		return new String(JsonStringEncoder.getInstance().quoteAsString(safeValue(value)));
	}

	public String unescapeJson(String value) {
		try {
			return objectMapper.readValue("\"" + safeValue(value).replace("\"", "\\\"") + "\"", String.class);
		} catch (JsonProcessingException ex) {
			throw new IllegalArgumentException("Invalid escaped JSON string.", ex);
		}
	}

	public String queryJsonPath(String json, String path) {
		String normalizedPath = safeValue(path).trim();
		if (normalizedPath.isEmpty()) {
			throw new IllegalArgumentException("JSON path is required.");
		}

		JsonNode currentNode = readJsonNode(json).at(normalizedPath);
		if (currentNode.isMissingNode()) {
			throw new IllegalArgumentException("No JSON value found at path: " + normalizedPath);
		}

		return currentNode.isValueNode() ? currentNode.asText() : writePretty(currentNode);
	}

	private JsonNode readJsonNode(String json) {
		try {
			JsonNode node = objectMapper.readTree(safeValue(json));
			if (node.isMissingNode()) {
				throw new IllegalArgumentException("Enter a JSON value.");
			}
			return node;
		} catch (JsonProcessingException ex) {
			throw new IllegalArgumentException("Invalid JSON input.", ex);
		}
	}

	private String writePretty(JsonNode node) {
		try {
			return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(node);
		} catch (JsonProcessingException ex) {
			throw new IllegalArgumentException("Unable to format JSON output.", ex);
		}
	}

	private String writeCompact(JsonNode node) {
		try {
			return objectMapper.writeValueAsString(node);
		} catch (JsonProcessingException ex) {
			throw new IllegalArgumentException("Unable to minify JSON output.", ex);
		}
	}

	private String safeValue(String value) {
		return value == null ? "" : value;
	}
}
