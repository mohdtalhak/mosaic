package com.mosaic.backend.insights;

import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.insights.AiDtos.ChatRequest;
import com.mosaic.backend.insights.AiDtos.ChatResponse;
import com.mosaic.backend.insights.AiDtos.InsightsResponse;
import com.mosaic.backend.insights.AiThreadService.Reply;
import com.mosaic.backend.insights.AiThreadService.ThreadDetail;
import com.mosaic.backend.insights.AiThreadService.ThreadSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** AI insights and chat. OWNER and MANAGER only (set in SecurityConfig). */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class InsightsController {

    public record ThreadQuestion(String question) {
    }

    public record ThreadRename(String title) {
    }

    private final InsightsService service;
    private final AiThreadService threads;

    @GetMapping("/insights")
    public InsightsResponse insights(@RequestParam(defaultValue = "false") boolean refresh) {
        return service.insights(TenantContext.get(), refresh);
    }

    // one-off question without saving anything
    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest request) {
        return service.chat(TenantContext.get(), request);
    }

    // ---------- saved conversations (each person sees only their own) ----------

    @GetMapping("/threads")
    public List<ThreadSummary> listThreads(Authentication auth) {
        return threads.list(TenantContext.get(), userId(auth));
    }

    @PostMapping("/threads")
    @ResponseStatus(HttpStatus.CREATED)
    public ThreadSummary createThread(Authentication auth) {
        return threads.create(TenantContext.get(), userId(auth));
    }

    @GetMapping("/threads/{id}")
    public ThreadDetail getThread(@PathVariable Long id, Authentication auth) {
        return threads.get(id, TenantContext.get(), userId(auth));
    }

    @PostMapping("/threads/{id}/chat")
    public Reply askInThread(@PathVariable Long id, @RequestBody ThreadQuestion body, Authentication auth) {
        return threads.ask(id, TenantContext.get(), userId(auth), body == null ? null : body.question());
    }

    @PatchMapping("/threads/{id}")
    public ThreadSummary renameThread(@PathVariable Long id, @RequestBody ThreadRename body, Authentication auth) {
        return threads.rename(id, TenantContext.get(), userId(auth), body == null ? null : body.title());
    }

    @DeleteMapping("/threads/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteThread(@PathVariable Long id, Authentication auth) {
        threads.delete(id, TenantContext.get(), userId(auth));
    }

    private Long userId(Authentication auth) {
        return (Long) auth.getPrincipal();
    }
}