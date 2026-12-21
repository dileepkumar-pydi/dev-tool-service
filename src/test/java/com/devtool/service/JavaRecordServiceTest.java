package com.devtool.service;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.databind.ObjectMapper;

class JavaRecordServiceTest {
	private final ObjectMapper mapper = new ObjectMapper();
	private final JavaRecordService service = new JavaRecordService(mapper);

	@Test
	void compilesJava17AndBindsOriginalKeys(@TempDir Path dir) throws Exception {
		String json = """
				{"user-id":9000000000,"user_id":"a","class":true,"getClass":"x","1\\\"key":"quoted",
				 "items":[{"sku":"A"},{"price":2.25,"tags":[1,2]}],"values":[9999999999999999999999]}
				""";
		String code = service.generate(json, "OrderDto");
		assertTrue(code.contains("Long userId"));
		assertTrue(code.contains("String userId2"));
		assertTrue(code.contains("BigDecimal price"));
		assertTrue(code.contains("List<BigInteger>"));
		Path file = Files.writeString(dir.resolve("OrderDto.java"), code);
		assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
				"--release", "17", "-proc:none", file.toString()));
		try (var loader = new URLClassLoader(new URL[] {dir.toUri().toURL()}, getClass().getClassLoader())) {
			var order = mapper.readValue(json, loader.loadClass("OrderDto"));
			var result = mapper.readTree(mapper.writeValueAsBytes(order));
			for (String pointer : new String[] { "/user-id", "/user_id", "/class", "/getClass", "/1\"key",
					"/items/0/sku", "/items/1/price", "/items/1/tags", "/values" }) {
				assertEquals(mapper.readTree(json).at(pointer), result.at(pointer));
			}
		}
	}

	@Test
	void handlesAmbiguousTypesAndNameCollisions() {
		String code = service.generate("{\"item\":{},\"mixed\":[true,1],\"empty\":[],\"x\":null}", "ItemDto");
		assertTrue(code.contains("record ItemDto2()"));
		assertTrue(code.contains("List<Object> mixed"));
		assertTrue(code.contains("List<Object> empty"));
		assertTrue(code.contains("Object x"));
	}

	@Test
	void rejectsUnsafeNamesAndMalformedSamples() {
		for (String name : new String[] { "bad name", "String", "Demo() {}", "../File" }) {
			assertThrows(IllegalArgumentException.class, () -> service.generate("{}", name));
		}
		for (String input : new String[] { "[]", "", "null", "{\"x\":1,\"x\":2}", "{} {}", "[" }) {
			assertThrows(IllegalArgumentException.class, () -> service.generate(input, "Demo"));
		}
	}
}
