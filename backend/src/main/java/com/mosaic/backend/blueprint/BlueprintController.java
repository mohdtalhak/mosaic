package com.mosaic.backend.blueprint;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/blueprints")
@RequiredArgsConstructor
public class BlueprintController {

    private final BlueprintService service;

    @GetMapping
    public List<BlueprintResponse> list() {
        return service.list();
    }

    @GetMapping("/{code}")
    public BlueprintResponse get(@PathVariable String code) {
        return service.get(code);
    }

    @PostMapping("/{code}/apply")
    public ApplyResult apply(@PathVariable String code,
                             @RequestParam(defaultValue = "false") boolean sampleData,
                             @RequestBody(required = false) Personalization personalization) {
        return service.apply(code, sampleData, personalization);
    }
}