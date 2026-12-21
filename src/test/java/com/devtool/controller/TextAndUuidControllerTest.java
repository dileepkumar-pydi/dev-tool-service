package com.devtool.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashSet;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.devtool.service.ApiResponseFactory;
import com.devtool.service.TextToolService;
import com.devtool.service.UuidToolService;
import com.fasterxml.jackson.databind.ObjectMapper;

class TextAndUuidControllerTest {
	private final ApiResponseFactory responses = new ApiResponseFactory();
	private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
			new UuidToolController(new UuidToolService(), responses),
			new TextToolController(new TextToolService(), responses)).build();

	@Test
	void cleansBeforeSortingAndKeepsFirstSpelling() throws Exception {
		mvc.perform(post("/api/text/lines").contentType("application/json").content("""
				{"value":" Beta \\r\\nalpha\\n\\n BETA\\n","trim":true,"removeBlank":true,
				 "unique":true,"ignoreCase":true,"sort":"asc"}
				""")).andExpect(status().isOk()).andExpect(jsonPath("$.data.result").value("alpha\nBeta"));
	}

	@Test
	void preservesWhitespaceAndDuplicatesUnlessRequested() throws Exception {
		mvc.perform(post("/api/text/lines").contentType("application/json")
				.content("{\"value\":\" b\\na\\na\\n\"}")).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.result").value(" b\na\na\n"));
		mvc.perform(post("/api/text/lines").contentType("application/json")
				.content("{\"value\":\"a\\nb\",\"sort\":\"desc\"}"))
				.andExpect(jsonPath("$.data.result").value("b\na"));
		mvc.perform(post("/api/text/lines").contentType("application/json")
				.content("{\"value\":\"a\",\"sort\":\"unknown\"}")).andExpect(status().isBadRequest());
	}

	@Test
	void generatesBoundedBatchesOfVersionFourIds() throws Exception {
		for (int count : new int[] { 1, 1000 }) {
			var response = mvc.perform(post("/api/uuid/batch").param("count", String.valueOf(count)))
					.andExpect(status().isOk()).andReturn().getResponse();
			var ids = new HashSet<UUID>();
			for (var node : new ObjectMapper().readTree(response.getContentAsByteArray()).get("data")) {
				var id = UUID.fromString(node.asText());
				assertEquals(4, id.version());
				ids.add(id);
			}
			assertEquals(count, ids.size());
		}
		for (String count : new String[] { "0", "-1", "1001", "1.5" }) {
			mvc.perform(post("/api/uuid/batch").param("count", count)).andExpect(status().isBadRequest());
		}
	}

	@Test
	void normalizesCompactIdsAndRejectsShortGroups() throws Exception {
		mvc.perform(post("/api/uuid/validate").contentType("application/json")
				.content("{\"value\":\"123E4567E89B12D3A456426614174000\"}"))
				.andExpect(jsonPath("$.data.normalized").value("123e4567-e89b-12d3-a456-426614174000"));
		mvc.perform(post("/api/uuid/validate").contentType("application/json")
				.content("{\"value\":\"1-2-3-4-5\"}")).andExpect(jsonPath("$.data.valid").value(false));
	}
}
