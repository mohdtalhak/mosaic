package com.mosaic.backend.blueprint;

public record ApplyResult(String blueprintCode, boolean stagesReplaced, int stagesAdded,
                          int fieldsAdded, int rulesAdded, boolean sampleDataLoaded) {}