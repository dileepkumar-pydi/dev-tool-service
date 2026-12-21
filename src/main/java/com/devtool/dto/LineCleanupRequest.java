package com.devtool.dto;

public record LineCleanupRequest(String value, boolean trim, boolean removeBlank, boolean unique,
		boolean ignoreCase, String sort) {
}
