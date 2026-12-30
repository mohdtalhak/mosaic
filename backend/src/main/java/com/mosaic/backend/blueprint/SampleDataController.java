package com.mosaic.backend.blueprint;

import com.mosaic.backend.common.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/** "Clear demo data" for the owner. GET shows what would be removed, DELETE removes it. */
@RestController
@RequestMapping("/api/workspace/sample-data")
@RequiredArgsConstructor
public class SampleDataController {

    private final SampleDataCleaner cleaner;

    @GetMapping
    public Map<String, Object> status(Authentication auth) {
        requireOwner(auth);
        SampleDataCleaner.Counts c = cleaner.preview(TenantContext.get());
        return Map.of("hasSampleData", c.any(), "willRemove", c);
    }

    @DeleteMapping
    public Map<String, Object> clear(Authentication auth) {
        requireOwner(auth);
        return Map.of("cleared", cleaner.clear(TenantContext.get()));
    }

    private static void requireOwner(Authentication auth) {
        boolean owner = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_OWNER"));
        if (!owner) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner can do this.");
        }
    }
}