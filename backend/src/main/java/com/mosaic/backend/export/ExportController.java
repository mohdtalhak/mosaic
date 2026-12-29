package com.mosaic.backend.export;

import com.mosaic.backend.common.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** CSV downloads. OWNER and MANAGER only (set in SecurityConfig). */
@RestController
@RequestMapping("/api/export")
@RequiredArgsConstructor
public class ExportController {

    private final ExportService service;

    @GetMapping("/leads.csv")
    public ResponseEntity<byte[]> leads() {
        return csv("leads", service.leadsCsv(TenantContext.get()));
    }

    @GetMapping("/customers.csv")
    public ResponseEntity<byte[]> customers() {
        return csv("customers", service.customersCsv(TenantContext.get()));
    }

    @GetMapping("/tasks.csv")
    public ResponseEntity<byte[]> tasks() {
        return csv("tasks", service.tasksCsv(TenantContext.get()));
    }

    private static ResponseEntity<byte[]> csv(String what, byte[] body) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"mosaic-" + what + "-" + LocalDate.now() + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(body);
    }
}