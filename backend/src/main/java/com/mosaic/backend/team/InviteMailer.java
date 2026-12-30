package com.mosaic.backend.team;

import com.mosaic.backend.company.CompanyRepository;
import com.mosaic.backend.user.Role;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Sends the "you have been added to a team" email. Failures are only logged, they never break the request. */
@Slf4j
@Component
public class InviteMailer {

    private final JavaMailSender mailSender;
    private final CompanyRepository companyRepository;
    private final boolean enabled;
    private final String from;
    private final String siteUrl;

    public InviteMailer(JavaMailSender mailSender, CompanyRepository companyRepository,
                        @Value("${mosaic.mail.enabled:false}") boolean enabled,
                        @Value("${spring.mail.username:}") String from,
                        @Value("${mosaic.mail.site-url:}") String siteUrl) {
        this.mailSender = mailSender;
        this.companyRepository = companyRepository;
        this.enabled = enabled;
        this.from = from;
        this.siteUrl = siteUrl;
    }

    @Async
    public void sendInvite(Long companyId, String to, String fullName, Role role, boolean googleOnly) {
        if (!enabled) {
            log.info("Invite email to {} not sent: mosaic.mail.enabled is false", to);
            return;
        }
        if (from == null || from.isBlank()) {
            log.warn("Invite email to {} not sent: spring.mail.username is not set", to);
            return;
        }
        try {
            String business = companyRepository.findById(companyId)
                    .map(c -> c.getName()).orElse("your team");
            String roleText = role.name().toLowerCase();
            String how = googleOnly
                    ? "To get in, open Mosaic and choose Sign in with Google. Use this email address: " + to
                    : "To get in, open Mosaic and sign in with this email address and the password your owner gave you.";

            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(msg, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, "UTF-8");
            h.setFrom(from, "Mosaic Team");
            h.setTo(to);
            h.setSubject("You have been added to " + business + " on Mosaic");
            boolean banner = new ClassPathResource("mail/banner.png").exists();

            String plain = "Hi " + fullName + ",\n\nYou have been added to " + business + " on Mosaic as "
                    + roleText + ".\n\n" + how + "\n"
                    + (siteUrl == null || siteUrl.isBlank() ? "" : "\n" + siteUrl + "\n")
                    + "\nIf you were not expecting this, you can ignore this email.\n\nTeam BitBusters\n";

            StringBuilder html = new StringBuilder();
            html.append("<div style=\"background:#ffffff;font-family:Arial,Helvetica,sans-serif;color:#2b2b2b;")
                    .append("max-width:600px;margin:0 auto;font-size:15px;line-height:1.55\">");
            if (banner) {
                html.append("<img src=\"cid:banner\" alt=\"Mosaic\" style=\"width:100%;display:block;border-radius:6px\">");
            }
            html.append("<p>Hi ").append(esc(fullName)).append(",</p>")
                    .append("<p>You have been added to <b>").append(esc(business)).append("</b> on Mosaic as <b>")
                    .append(esc(roleText)).append("</b>.</p>")
                    .append("<p>").append(esc(how)).append("</p>");
            if (siteUrl != null && !siteUrl.isBlank()) {
                html.append("<p><a href=\"").append(esc(siteUrl)).append("\" style=\"background:#e94b4b;color:#ffffff;")
                        .append("padding:10px 18px;border-radius:6px;text-decoration:none;display:inline-block\">")
                        .append("Open Mosaic</a></p>");
            }
            html.append("<p><b>Team BitBusters</b></p>")
                    .append("<p style=\"color:#9a9088;font-size:12px\">If you were not expecting this, you can ignore this email.</p>")
                    .append("</div>");

            h.setText(plain, html.toString());
            if (banner) {
                h.addInline("banner", new ClassPathResource("mail/banner.png"));
            }
            mailSender.send(msg);
            log.info("Invite email sent to {}", to);
        } catch (Exception e) {
            log.warn("Invite email to {} failed: {}", to, e.getMessage());
        }
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}