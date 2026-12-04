package com.mosaic.backend.customfield;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/custom-fields")
@RequiredArgsConstructor
public class CustomFieldController {

    private final CustomFieldService service;

    @GetMapping
    public List<FieldResponse> list(@RequestParam(required = false) EntityType entityType) {
        return service.list(entityType);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FieldResponse create(@Valid @RequestBody FieldRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public FieldResponse update(@PathVariable Long id, @Valid @RequestBody UpdateFieldRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}