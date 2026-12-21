package com.devtool.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import javax.lang.model.SourceVersion;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.io.JsonStringEncoder;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class JavaRecordService {
	private static final Set<String> RESERVED = Set.of("clone", "finalize", "getClass", "hashCode", "notify",
			"notifyAll", "toString", "wait", "record", "yield", "sealed", "permits", "var");
	private static final Set<String> TYPES = Set.of("String", "Boolean", "Integer", "Long", "Object", "BigDecimal",
			"BigInteger", "List", "JsonProperty", "Record");
	private final ObjectMapper mapper;

	public JavaRecordService(ObjectMapper mapper) {
		this.mapper = mapper.copy().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
				DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY, DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
	}

	public String generate(String value, String name) {
		if (name == null || !name.matches("[A-Z][a-zA-Z0-9_]{0,63}") || TYPES.contains(name)) {
			throw new IllegalArgumentException("Choose a record name like OrderDto, starting with an uppercase letter.");
		}
		if (value == null || value.length() > 200_000) {
			throw new IllegalArgumentException("Provide a JSON sample of at most 200,000 characters.");
		}
		try {
			JsonNode root = mapper.readTree(value);
			if (!root.isObject()) {
				throw new IllegalArgumentException("Use a JSON object as the root of your sample.");
			}
			return new Generator().source(name, root);
		} catch (JsonProcessingException ex) {
			throw new IllegalArgumentException("Check your JSON syntax and remove duplicate keys.", ex);
		}
	}

	// A separate name registry for each request keeps generated types independent.
	private static final class Generator {
		private final Set<String> types = new HashSet<>(TYPES);
		private final Set<String> imports = new TreeSet<>();
		private final List<String> nested = new ArrayList<>();

		String source(String name, JsonNode root) {
			types.add(name);
			String header = declaration(name, List.of(root), 0);
			String body = nested.isEmpty() ? "" : "\n" + String.join("\n", nested).indent(4);
			String code = "public " + header + " {" + body + "}\n";
			return imports.isEmpty() ? code : String.join("\n", imports) + "\n\n" + code;
		}

		String imported(String type) {
			imports.add("import " + type + ";");
			return type.substring(type.lastIndexOf('.') + 1);
		}

		String declaration(String name, List<JsonNode> samples, int depth) {
			var fields = new LinkedHashMap<String, List<JsonNode>>();
			for (JsonNode sample : samples) {
				sample.fields().forEachRemaining(entry ->
						fields.computeIfAbsent(entry.getKey(), key -> new ArrayList<>()).add(entry.getValue()));
			}
			if (fields.size() > 200) throw new IllegalArgumentException("Limit each record to 200 fields.");
			Set<String> names = new HashSet<>();
			List<String> parts = new ArrayList<>();
			fields.forEach((key, values) -> {
				if (key.isEmpty() || key.length() > 128) {
					throw new IllegalArgumentException("Use property names between 1 and 128 characters.");
				}
				String field = unique(identifier(key), names);
				if (!key.equals(field)) imported("com.fasterxml.jackson.annotation.JsonProperty");
				String annotation = key.equals(field) ? "" : "@JsonProperty(\""
						+ new String(JsonStringEncoder.getInstance().quoteAsString(key)) + "\") ";
				parts.add(annotation + infer(values, field, depth + 1) + " " + field);
			});
			String args = parts.isEmpty() ? "" : "\n    " + String.join(",\n    ", parts) + "\n";
			return "record " + name + "(" + args + ")";
		}

		String infer(List<JsonNode> values, String field, int depth) {
			if (depth > 20 || types.size() > 110) throw new IllegalArgumentException("Use a smaller, shallower sample.");
			List<JsonNode> nodes = values.stream().filter(node -> !node.isNull()).toList();
			if (nodes.isEmpty()) return "Object";
			if (nodes.stream().allMatch(JsonNode::isTextual)) return "String";
			if (nodes.stream().allMatch(JsonNode::isBoolean)) return "Boolean";
			if (nodes.stream().allMatch(JsonNode::isNumber)) {
				if (!nodes.stream().allMatch(JsonNode::isIntegralNumber)) return imported("java.math.BigDecimal");
				if (nodes.stream().allMatch(JsonNode::canConvertToInt)) return "Integer";
				return nodes.stream().allMatch(JsonNode::canConvertToLong) ? "Long" : imported("java.math.BigInteger");
			}
			if (nodes.stream().allMatch(JsonNode::isArray)) {
				List<JsonNode> items = new ArrayList<>();
				nodes.forEach(array -> array.forEach(items::add));
				return imported("java.util.List") + "<" + infer(items, field, depth + 1) + ">";
			}
			if (nodes.stream().allMatch(JsonNode::isObject)) {
				String type = unique(Character.toUpperCase(field.charAt(0)) + field.substring(1) + "Dto", types);
				nested.add("public " + declaration(type, nodes, depth) + " {}");
				return type;
			}
			return "Object";
		}

		static String identifier(String key) {
			StringBuilder result = new StringBuilder();
			for (String word : key.split("[^a-zA-Z0-9]+")) {
				if (word.isEmpty()) continue;
				result.append(result.isEmpty() ? Character.toLowerCase(word.charAt(0)) : Character.toUpperCase(word.charAt(0)));
				result.append(word.substring(1));
			}
			if (result.isEmpty() || Character.isDigit(result.charAt(0))) result.insert(0, "field");
			String id = result.toString();
			return SourceVersion.isKeyword(id) || RESERVED.contains(id) ? id + "_" : id;
		}

		static String unique(String base, Set<String> used) {
			String name = base;
			for (int suffix = 2; !used.add(name); suffix++) name = base + suffix;
			return name;
		}
	}
}
