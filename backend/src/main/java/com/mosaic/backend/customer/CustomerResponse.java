package com.mosaic.backend.customer;

import java.time.Instant;
import java.util.Map;

public record CustomerResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        String source,
        Map<String, Object> customData,
        Instant createdAt
) {
    public static CustomerResponse from(Customer c) {
        return new CustomerResponse(c.getId(), c.getFullName(), c.getEmail(),
                c.getPhone(), c.getSource(), c.getCustomData(), c.getCreatedAt());
    }
}