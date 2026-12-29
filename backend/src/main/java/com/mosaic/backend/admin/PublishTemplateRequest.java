package com.mosaic.backend.admin;

import java.util.Map;

public record PublishTemplateRequest(
        String code,
        String name,
        String description,
        String businessType,
        Integer priceMonthly,      // optional. Rupees per month, 1 to 5000. Default 149 for new templates
        Map<String, Object> definition
) {}