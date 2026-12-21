package com.devtool.dto;

public record CronPreviewRequest(String expression, String zoneId, String start, int count) {
}
