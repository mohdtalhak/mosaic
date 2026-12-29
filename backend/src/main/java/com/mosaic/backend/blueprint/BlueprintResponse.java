package com.mosaic.backend.blueprint;

import java.util.Map;

public record BlueprintResponse(String code, String name, String description,
                                String businessType, Integer priceMonthly,
                                Map<String, Object> definition) {

    public static BlueprintResponse from(Blueprint b) {
        return new BlueprintResponse(b.getCode(), b.getName(), b.getDescription(),
                b.getBusinessType(), b.getPriceMonthly(), b.getDefinition());
    }
}