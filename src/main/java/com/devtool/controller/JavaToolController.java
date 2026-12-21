package com.devtool.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.devtool.dto.ApiResponse;
import com.devtool.dto.CronOccurrence;
import com.devtool.dto.CronPreviewRequest;
import com.devtool.dto.ErrorResponse;
import com.devtool.dto.JavaRecordRequest;
import com.devtool.dto.ValueResponse;
import com.devtool.service.ApiResponseFactory;
import com.devtool.service.CronPreviewService;
import com.devtool.service.JavaRecordService;

@RestController
@RequestMapping("/api/java")
public class JavaToolController {
	private final JavaRecordService service;
	private final CronPreviewService cron;
	private final ApiResponseFactory responses;

	public JavaToolController(JavaRecordService service, CronPreviewService cron, ApiResponseFactory responses) {
		this.service = service;
		this.cron = cron;
		this.responses = responses;
	}

	@PostMapping("/cron")
	public ApiResponse<List<CronOccurrence>> preview(@RequestBody CronPreviewRequest request) {
		return responses.success(cron.preview(request), "Schedule preview generated.");
	}

	@PostMapping("/record")
	public ApiResponse<ValueResponse> recordSource(@RequestBody JavaRecordRequest request) {
		return responses.success(new ValueResponse("JSON to Java record", service.generate(request.value(), request.name())),
				"Java record generated.");
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<ApiResponse<ErrorResponse>> invalid(IllegalArgumentException ex) {
		return ResponseEntity.badRequest().body(responses.badRequest(new ErrorResponse(ex.getMessage()), ex.getMessage()));
	}
}
