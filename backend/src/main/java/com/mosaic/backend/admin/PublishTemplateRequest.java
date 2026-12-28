package com.mosaic.backend.admin;

import java.util.Map;

public record PublishTemplateRequest(
        String code,
        String name,
        String description,
        String businessType,
        Map<String, Object> definition
) {}