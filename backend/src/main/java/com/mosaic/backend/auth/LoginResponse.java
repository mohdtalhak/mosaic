package com.mosaic.backend.auth;

public record LoginResponse(String token, Long companyId, String role, String fullName) {}