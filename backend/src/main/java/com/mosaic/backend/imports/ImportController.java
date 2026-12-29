package com.mosaic.backend.imports;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.Map;

// Owner and manager only (see SecurityConfig). The company always comes from the token.
@RestController
@RequestMapping("/api/import")
@RequiredArgsConstructor
public class ImportController {

    private final ImportService service;

    // rows: first row = column headers, then the data rows, all as text
    public record PreviewRequest(@NotBlank String entity,
                                 @NotNull @Size(min = 2, max = 500) List<List<String>> rows) {}

    public record CommitRequest(@NotBlank String entity,
                                @NotNull @Size(min = 1, max = 500) List<ImportRecord> records) {}

    @PostMapping("/ai-preview")
    public ImportPreviewResponse preview(@Valid @RequestBody PreviewRequest req) {
        return service.preview(req.entity(), req.rows());
    }

    // Re-checks cleaned rows without the AI. "defaults" fills required fields the sheet did not have: {"service": "Haircut"}
    public record CheckRequest(@NotBlank String entity,
                               @NotNull @Size(min = 1, max = 500) List<ImportRecord> records,
                               Map<String, Object> defaults) {}

    @PostMapping("/check")
    public ImportPreviewResponse check(@Valid @RequestBody CheckRequest req) {
        return service.recheck(req.entity(), req.records(), req.defaults());
    }

    @PostMapping("/commit")
    public ImportCommitResponse commit(@Valid @RequestBody CommitRequest req) {
        return service.commit(req.entity(), req.records());
    }
}
