package com.mosaic.backend.pipeline;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pipeline-stages")
@RequiredArgsConstructor
public class PipelineStageController {

    private final PipelineStageService service;

    @GetMapping
    public List<StageResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StageResponse create(@Valid @RequestBody StageRequest req) {
        return service.create(req);
    }

    // Drag and drop: the full list of stage ids in the new order
    @PutMapping("/order")
    public List<StageResponse> reorder(@Valid @RequestBody ReorderRequest req) {
        return service.reorder(req);
    }

    @PutMapping("/{id}")
    public StageResponse rename(@PathVariable Long id, @Valid @RequestBody StageRequest req) {
        return service.rename(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}