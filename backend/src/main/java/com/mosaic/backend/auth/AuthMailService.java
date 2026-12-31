package com.mosaic.backend.auth;

import com.mosaic.backend.user.AppUser;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

// Sends the "verify your email" and "reset your password" emails. Never blocks or breaks the request.
@Slf4j
@Service
public class AuthMailService {

    private final AuthTokenService tokens;
    private final ObjectProvider<JavaMailSender> senderProvider;
    private final String frontendUrl;
    private final String from;
    private final String bannerUrl;
    private final boolean enabled;

    public AuthMailService(AuthTokenService tokens,
                           ObjectProvider<JavaMailSender> senderProvider,
                           @Value("${mosaic.frontend.url:http://localhost:5173}") String frontendUrl,
                           @Value("${spring.mail.username:}") String from,
                           @Value("${mosaic.mail.banner-url:}") String bannerUrl,
                           @Value("${mosaic.mail.enabled:true}") boolean enabled) {
        this.tokens = tokens;
        this.senderProvider = senderProvider;
        this.frontendUrl = frontendUrl.trim().replaceAll("/+$", "");
        this.from = from == null ? "" : from.trim();
        this.bannerUrl = bannerUrl == null ? "" : bannerUrl.trim();
        this.enabled = enabled;
    }

    public void sendVerification(AppUser user) {
        String token = tokens.issue(user.getId(), AuthToken.Purpose.VERIFY_EMAIL, Duration.ofHours(24));
        send(user, "Verify your email for Mosaic", "Welcome to Mosaic",
                "Please confirm your email address to start using your workspace.",
                "Verify my email", frontendUrl + "/verify-email?token=" + token,
                "This link works for 24 hours. If you did not create a Mosaic account, you can ignore this email.");
    }

    public void sendPasswordReset(AppUser user) {
        String token = tokens.issue(user.getId(), AuthToken.Purpose.RESET_PASSWORD, Duration.ofHours(1));
        send(user, "Reset your Mosaic password", "Reset your password",
                "We got a request to reset the password for your Mosaic account.",
                "Choose a new password", frontendUrl + "/reset-password?token=" + token,
                "This link works for 1 hour. If you did not ask for this, you can ignore this email, your password stays the same.");
    }

    private void send(AppUser user, String subject, String heading, String intro,
                      String button, String link, String footer) {
        JavaMailSender sender = senderProvider.getIfAvailable();
        if (!enabled || sender == null) {
            // Local testing: mail is off, so the link is printed here instead
            log.info("Mail is off. '{}' link for {}: {}", subject, user.getEmail(), link);
            return;
        }
        String to = user.getEmail();
        String name = user.getFullName() == null ? "there" : user.getFullName();
        String html = html(name, heading, intro, button, link, footer);
        String plain = "Hi " + name + ",\n\n" + intro + "\n\n" + link + "\n\n" + footer + "\n";

        CompletableFuture.runAsync(() -> {
            try {
                MimeMessage msg = sender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
                if (!from.isBlank()) {
                    helper.setFrom(from, "Mosaic");
                }
                helper.setTo(to);
                helper.setSubject(subject);
                helper.setText(plain, html);
                sender.send(msg);
            } catch (Exception e) {
                log.warn("Could not send '{}' email to {}: {}", subject, to, e.getMessage());
            }
        });
    }

    private String html(String name, String heading, String intro, String button, String link, String footer) {
        String banner = bannerUrl.isEmpty() ? ""
                : "<img src=\"" + bannerUrl + "\" alt=\"Mosaic\" style=\"max-width:520px;display:block;margin:0 auto 16px\">";
        return "<div style=\"font-family:Arial,sans-serif;max-width:520px;margin:auto;color:#222\">"
                + banner
                + "<h2 style=\"margin:0 0 12px\">" + HtmlUtils.htmlEscape(heading) + "</h2>"
                + "<p>Hi " + HtmlUtils.htmlEscape(name) + ",</p>"
                + "<p>" + HtmlUtils.htmlEscape(intro) + "</p>"
                + "<p style=\"margin:24px 0\"><a href=\"" + link + "\" style=\"background:#4f46e5;color:#fff;"
                + "padding:12px 22px;border-radius:6px;text-decoration:none;display:inline-block\">"
                + HtmlUtils.htmlEscape(button) + "</a></p>"
                + "<p style=\"font-size:13px;color:#666\">Or copy this link into your browser:<br>" + link + "</p>"
                + "<p style=\"font-size:13px;color:#666\">" + HtmlUtils.htmlEscape(footer) + "</p>"
                + "</div>";
    }
}