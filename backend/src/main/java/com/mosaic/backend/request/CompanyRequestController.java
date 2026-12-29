package com.mosaic.backend.request;

import com.mosaic.backend.blueprint.BlueprintService;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.mail.MailService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/api/requests")
@RequiredArgsConstructor
public class CompanyRequestController {

    private final TemplateRequestRepository repository;
    private final BlueprintService blueprintService;
    private final RequestRateLimiter limiter;
    private final MailService mailService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TemplateRequest create(@Valid @RequestBody TemplateRequestDto dto) {
        Long companyId = TenantContext.get();   // from the token, never from the body
        if (!limiter.allow("co|" + companyId, 10, 60 * 60 * 1000L)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Try again later.");
        }
        String code = (dto.templateCode() == null || dto.templateCode().isBlank())
                ? null : dto.templateCode().trim();
        if (code != null && !blueprintService.exists(code)) {
            throw new IllegalArgumentException("Unknown templateCode");
        }
        TemplateRequest r = new TemplateRequest();
        r.setCompanyId(companyId);
        r.setKind(dto.kind() == null ? "CHANGE" : dto.kind());
        r.setTemplateCode(code);
        r.setBusinessType(dto.businessType().trim());
        r.setDetails(dto.details().trim());
        r.setContactEmail(dto.contactEmail().trim());
        r.setContactName(dto.contactName());
        TemplateRequest saved = repository.save(r);

        mailService.newRequestToTeam(saved);
        mailService.requestReceived(saved);
        return saved;
    }

    // The owner's own requests, with status and our reply
    @GetMapping
    public List<TemplateRequest> mine() {
        return repository.findByCompanyIdOrderByCreatedAtDesc(TenantContext.get());
    }
}