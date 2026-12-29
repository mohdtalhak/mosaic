package com.mosaic.backend.admin;

import com.mosaic.backend.blueprint.BlueprintResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/blueprints")
@RequiredArgsConstructor
public class AdminTemplateController {

    private final AdminKeyGuard guard;
    private final TemplateAdminService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BlueprintResponse create(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                    @RequestBody PublishTemplateRequest body) {
        guard.check(key);
        return service.create(body);
    }

    @PutMapping("/{code}")
    public BlueprintResponse update(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                    @PathVariable String code,
                                    @RequestBody PublishTemplateRequest body) {
        guard.check(key);
        return service.update(code, body);
    }

    // body: { "priceMonthly": 199 }
    @PatchMapping("/{code}/price")
    public BlueprintResponse price(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                   @PathVariable String code,
                                   @RequestBody Map<String, Integer> body) {
        guard.check(key);
        return service.setPrice(code, body.get("priceMonthly"));
    }

    @GetMapping("/export")
    public List<PublishTemplateRequest> export(
            @RequestHeader(value = "X-Admin-Key", required = false) String key) {
        guard.check(key);
        return service.exportAll();
    }
}