package com.mosaic.backend.request;

import com.mosaic.backend.blueprint.BlueprintService;
import com.mosaic.backend.mail.MailService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicRequestController {

    private final TemplateRequestRepository repository;
    private final BlueprintService blueprintService;
    private final RequestRateLimiter limiter;
    private final MailService mailService;

    @PostMapping("/template-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> create(@Valid @RequestBody TemplateRequestDto dto,
                                      HttpServletRequest http) {
        // 5 requests per hour per IP
        if (!limiter.allow("req|" + http.getRemoteAddr(), 5, 60 * 60 * 1000L)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many requests. Please try again later.");
        }
        String code = (dto.templateCode() == null || dto.templateCode().isBlank())
                ? null : dto.templateCode().trim();
        if (code != null && !blueprintService.exists(code)) {
            throw new IllegalArgumentException("Unknown templateCode");
        }
        TemplateRequest r = new TemplateRequest();
        r.setKind(dto.kind() == null ? "NEW_TEMPLATE" : dto.kind());
        r.setTemplateCode(code);
        r.setBusinessType(dto.businessType().trim());
        r.setDetails(dto.details().trim());
        r.setContactEmail(dto.contactEmail().trim());
        r.setContactName(dto.contactName());
        TemplateRequest saved = repository.save(r);

        mailService.newRequestToTeam(saved);   // to us
        mailService.requestReceived(saved);    // to the visitor
        return Map.of("message", "Received. Our team will reply within 2 working days.");
    }
}