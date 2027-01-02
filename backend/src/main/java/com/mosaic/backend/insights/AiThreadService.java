package com.mosaic.backend.insights;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.insights.AiDtos.ChatRequest;
import com.mosaic.backend.insights.AiDtos.ChatResponse;
import com.mosaic.backend.insights.AiDtos.ChatTurn;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Saved AI conversations. A thread belongs to one person inside one company; nobody else can open it.
 * The AI itself still only ever sees counts (see InsightsService), never personal details.
 */
@Service
@RequiredArgsConstructor
public class AiThreadService {

    private static final int MAX_MESSAGES = 100;
    private static final int MAX_TITLE = 60;
    private static final int HISTORY_TURNS = 6;

    private final JdbcTemplate jdbc;
    private final InsightsService insights;

    public record ThreadSummary(Long id, String title, Instant createdAt, Instant updatedAt) {
    }

    public record MessageView(Long id, String role, String text, String confidence, List<String> doubts,
                              String askBack, Instant createdAt) {
    }

    public record ThreadDetail(Long id, String title, List<MessageView> messages) {
    }

    public record Reply(Long threadId, String title, MessageView answer) {
    }

    private static final RowMapper<ThreadSummary> THREAD = (rs, i) ->
            new ThreadSummary(rs.getLong(1), rs.getString(2),
                    rs.getTimestamp(3).toInstant(), rs.getTimestamp(4).toInstant());

    private static final RowMapper<MessageView> MESSAGE = (rs, i) -> {
        String doubts = rs.getString(5);
        return new MessageView(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                doubts == null || doubts.isBlank() ? List.of() : List.of(doubts.split("\n")),
                rs.getString(6), rs.getTimestamp(7).toInstant());
    };

    // ---------- reading ----------

    public List<ThreadSummary> list(Long companyId, Long userId) {
        return jdbc.query("select id, title, created_at, updated_at from ai_thread "
                + "where company_id = ? and user_id = ? order by updated_at desc, id desc limit 50",
                THREAD, companyId, userId);
    }

    public ThreadDetail get(Long threadId, Long companyId, Long userId) {
        ThreadSummary t = find(threadId, companyId, userId);
        List<MessageView> messages = jdbc.query("select id, role, content, confidence, doubts, ask_back, created_at "
                + "from ai_message where thread_id = ? and company_id = ? order by id",
                MESSAGE, threadId, companyId);
        return new ThreadDetail(t.id(), t.title(), messages);
    }

    // ---------- writing ----------

    public ThreadSummary create(Long companyId, Long userId) {
        Long id = jdbc.queryForObject(
                "insert into ai_thread (company_id, user_id) values (?, ?) returning id",
                Long.class, companyId, userId);
        return find(id, companyId, userId);
    }

    public ThreadSummary rename(Long threadId, Long companyId, Long userId, String title) {
        find(threadId, companyId, userId);
        String clean = oneLine(title);
        if (clean.isEmpty() || clean.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The title must be 1 to 120 characters.");
        }
        jdbc.update("update ai_thread set title = ? where id = ? and company_id = ? and user_id = ?",
                clean, threadId, companyId, userId);
        return find(threadId, companyId, userId);
    }

    public void delete(Long threadId, Long companyId, Long userId) {
        int rows = jdbc.update("delete from ai_thread where id = ? and company_id = ? and user_id = ?",
                threadId, companyId, userId);
        if (rows == 0) {
            throw new ResourceNotFoundException("Conversation not found");
        }
    }

    /** Asks the AI using the saved conversation, saves the question and the answer, returns the answer. */
    public Reply ask(Long threadId, Long companyId, Long userId, String questionRaw) {
        ThreadSummary thread = find(threadId, companyId, userId);
        String question = questionRaw == null ? "" : questionRaw.trim();

        Long count = jdbc.queryForObject("select count(*) from ai_message where thread_id = ?", Long.class, threadId);
        if (count != null && count >= MAX_MESSAGES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "This conversation is full. Please start a new one.");
        }

        // the last few messages, oldest first
        List<ChatTurn> turns = new ArrayList<>(jdbc.query(
                "select role, content from ai_message where thread_id = ? order by id desc limit " + HISTORY_TURNS,
                (rs, i) -> new ChatTurn(rs.getString(1), rs.getString(2)), threadId));
        Collections.reverse(turns);

        // the AI call itself checks the question, the rate limit and whether the AI is on
        ChatResponse r = insights.chat(companyId, new ChatRequest(question, turns));

        jdbc.update("insert into ai_message (thread_id, company_id, role, content) values (?, ?, 'user', ?)",
                threadId, companyId, cut(question, 2000));
        String doubts = r.doubts() == null || r.doubts().isEmpty() ? null : cut(String.join("\n", r.doubts()), 1500);
        Long answerId = jdbc.queryForObject("insert into ai_message "
                        + "(thread_id, company_id, role, content, confidence, doubts, ask_back) "
                        + "values (?, ?, 'assistant', ?, ?, ?, ?) returning id",
                Long.class, threadId, companyId, cut(r.answer(), 2000), r.confidence(), doubts,
                r.askBack() == null ? null : cut(r.askBack(), 300));

        String title = "New chat".equals(thread.title()) ? cut(oneLine(question), MAX_TITLE) : thread.title();
        jdbc.update("update ai_thread set title = ?, updated_at = now() where id = ? and company_id = ?",
                title, threadId, companyId);

        return new Reply(threadId, title,
                new MessageView(answerId, "assistant", r.answer(), r.confidence(),
                        r.doubts() == null ? List.of() : r.doubts(), r.askBack(), Instant.now()));
    }

    // ---------- helpers ----------

    private ThreadSummary find(Long threadId, Long companyId, Long userId) {
        List<ThreadSummary> rows = jdbc.query("select id, title, created_at, updated_at from ai_thread "
                + "where id = ? and company_id = ? and user_id = ?", THREAD, threadId, companyId, userId);
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Conversation not found");
        }
        return rows.get(0);
    }

    private static String oneLine(String s) {
        return s == null ? "" : s.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").trim();
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}