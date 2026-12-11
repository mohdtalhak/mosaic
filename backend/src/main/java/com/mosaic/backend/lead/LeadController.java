package com.mosaic.backend.lead;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/leads")
@RequiredArgsConstructor
public class LeadController {

    private final LeadService service;

    @GetMapping
    public List<LeadResponse> list(@RequestParam(required = false) Long stageId,
                                   @RequestParam(required = false) String q) {
        return service.list(stageId, q);
    }

    @GetMapping("/{id}")
    public LeadResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LeadResponse create(@Valid @RequestBody LeadRequest req) {
        return service.create(req);
    }

    @PostMapping("/{id}/convert")
    public ConvertLeadResponse convert(@PathVariable Long id,
                                       @RequestBody(required = false) ConvertLeadRequest req) {
        return service.convert(id, req);
    }

    @PutMapping("/{id}")
    public LeadResponse update(@PathVariable Long id, @Valid @RequestBody LeadRequest req) {
        return service.update(id, req);
    }

    @PatchMapping("/{id}/stage")
    public LeadResponse move(@PathVariable Long id, @Valid @RequestBody MoveLeadRequest req) {
        return service.move(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}