package com.mosaic.backend.insights;

import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.insights.AiDtos.ChatRequest;
import com.mosaic.backend.insights.AiDtos.ChatResponse;
import com.mosaic.backend.insights.AiDtos.InsightsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** AI insights and chat. OWNER and MANAGER only (set in SecurityConfig). */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class InsightsController {

    private final InsightsService service;

    @GetMapping("/insights")
    public InsightsResponse insights(@RequestParam(defaultValue = "false") boolean refresh) {
        return service.insights(TenantContext.get(), refresh);
    }

    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest request) {
        return service.chat(TenantContext.get(), request);
    }
}