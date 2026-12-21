package com.devtool.controller;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.devtool.dto.JsonValueRequest;
import com.devtool.service.ApiResponseFactory;
import com.devtool.service.JsonToolService;
import com.fasterxml.jackson.databind.ObjectMapper;

class JsonToolControllerTest {
	private final ObjectMapper mapper = new ObjectMapper();
	private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
			new JsonToolController(new JsonToolService(mapper), new ApiResponseFactory())).build();

	private ResultActions submit(String operation, String value) throws Exception {
		return mvc.perform(post("/api/json/" + operation).contentType("application/json")
				.content(mapper.writeValueAsString(new JsonValueRequest(value))));
	}

	private String convert(String operation, String value) throws Exception {
		var response = submit(operation, value).andExpect(status().isOk()).andReturn().getResponse();
		return mapper.readTree(response.getContentAsByteArray()).at("/data/result").textValue();
	}

	@Test
	void sortsNestedKeysWithoutReorderingArrays() throws Exception {
		String input = "{\"z\":2,\"a\":[{\"d\":4,\"b\":3},1]}";
		String sorted = convert("sort-keys", input);
		assertEquals(mapper.readTree(input), mapper.readTree(sorted));
		assertTrue(sorted.indexOf("\"a\"") < sorted.indexOf("\"z\""));
		assertTrue(sorted.indexOf("\"b\"") < sorted.indexOf("\"d\""));
	}

	@Test
	void roundTripsMixedRecordsAndEmptyArrays() throws Exception {
		String lines = "{\"text\":\"a\\nb\"}\nnull\ntrue\n[1,2]\n0.1234567890123456789";
		String array = convert("from-jsonl", lines.replace("\n", "\r\n") + "\r\n");
		assertEquals(lines, convert("to-jsonl", array));
		assertEquals("", convert("to-jsonl", "[]"));
		assertEquals(mapper.createArrayNode(), mapper.readTree(convert("from-jsonl", "")));
	}

	@Test
	void rejectsInvalidRecordsWithLineNumbers() throws Exception {
		for (String line : new String[] { "{", "1 2", "", "  " }) {
			submit("from-jsonl", "true\n" + line + "\nfalse").andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.status.description").value(containsString("line 2")));
		}
		submit("to-jsonl", "{}").andExpect(status().isBadRequest());
	}

	@Test
	void validationRejectsBlankTrailingAndDuplicateValues() throws Exception {
		for (String invalid : new String[] { " ", "{} {}", "{\"id\":1,\"id\":2}" }) {
			submit("validate", invalid).andExpect(status().isOk()).andExpect(jsonPath("$.data.valid").value(false));
		}
	}
}
