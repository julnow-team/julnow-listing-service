package com.julnow.listing.common;

// The one error body for every endpoint: { code, detail }
public record ErrorResponse(String code, String detail) {
}
