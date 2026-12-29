package com.mosaic.backend.mail;

import com.mosaic.backend.request.TemplateRequest;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class MailService {

    private final ObjectProvider<JavaMailSender> senderProvider;
    private final boolean enabled;
    private final String teamAddress;
    private final String from;
    private final String siteUrl;

    public MailService(ObjectProvider<JavaMailSender> senderProvider,
                       @Value("${mosaic.mail.enabled:false}") boolean enabled,
                       @Value("${mosaic.mail.team-address:}") String teamAddress,
                       @Value("${spring.mail.username:}") String from,
                       @Value("${mosaic.mail.site-url:}") String siteUrl) {
        this.senderProvider = senderProvider;
        this.enabled = enabled;
        this.teamAddress = teamAddress;
        this.from = from;
        this.siteUrl = siteUrl;
    }

    // 1. To our team: a new request arrived
    @Async
    public void newRequestToTeam(TemplateRequest r) {
        String who = r.getCompanyId() == null ? "visitor" : "company #" + r.getCompanyId();
        String plain = "A new request arrived.\n\n"
                + "Request #" + r.getId() + " (" + r.getKind() + ")\n"
                + "From: " + who + "\n"
                + "Contact: " + clean(r.getContactName(), 100) + " <" + clean(r.getContactEmail(), 200) + ">\n"
                + "Business type: " + clean(r.getBusinessType(), 100) + "\n"
                + "Template: " + (r.getTemplateCode() == null ? "-" : r.getTemplateCode()) + "\n\n"
                + "Details:\n" + r.getDetails() + "\n\n"
                + "Reply with: PATCH /api/admin/template-requests/" + r.getId() + "/status\n";
        deliver(teamAddress, "[Mosaic] New request #" + r.getId() + ": " + clean(r.getBusinessType(), 60),
                plain, MailTemplates.team(r));
    }

    // 2. To the person who asked: we got it, 2 working days
    @Async
    public void requestReceived(TemplateRequest r) {
        String plain = "Hi " + nameOf(r) + ",\n\n"
                + "Thanks for contacting Mosaic. We received your request for \""
                + clean(r.getBusinessType(), 60) + "\" and our team will reply within 2 working days.\n\n"
                + "Your reference number is #" + r.getId() + ".\n\n"
                + "Team BitBusters\nMosaic\n";
        deliver(r.getContactEmail(), "We received your request - Mosaic", plain,
                MailTemplates.received(r, nameOf(r), siteUrl));
    }

    // 3. To the person who asked: our answer
    @Async
    public void requestUpdated(TemplateRequest r) {
        String status = r.getStatus().replace('_', ' ').toLowerCase();
        String plain = "Hi " + nameOf(r) + ",\n\n"
                + "There is an update on your request #" + r.getId() + " (\""
                + clean(r.getBusinessType(), 60) + "\").\n\n"
                + "Status: " + status + "\n"
                + (r.getAdminReply() != null ? "\nMessage from our team:\n" + r.getAdminReply() + "\n" : "")
                + "\nTeam BitBusters\nMosaic\n";
        deliver(r.getContactEmail(), "Update on your Mosaic request #" + r.getId(), plain,
                MailTemplates.updated(r, nameOf(r), siteUrl));
    }

    private void deliver(String to, String subject, String plain, String html) {
        try {
            if (to == null || !to.matches("[^\\s@<>,;]+@[^\\s@<>,;]+\\.[^\\s@<>,;]+")) {
                log.warn("Mail skipped: invalid address");
                return;
            }
            if (!enabled) {
                log.info("MAIL (not sent, mosaic.mail.enabled=false)\n  To: {}\n  Subject: {}\n{}", to, subject, plain);
                return;
            }
            JavaMailSender sender = senderProvider.getIfAvailable();
            if (sender == null || from.isBlank()) {
                log.warn("Mail skipped: spring.mail is not configured");
                return;
            }
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(message, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, "UTF-8");
            h.setFrom(from, "Mosaic Team");
            h.setTo(to);
            h.setSubject(subject);
            h.setText(plain, html);                                        // plain text + HTML versions
            h.addInline("banner", new ClassPathResource("mail/banner.png")); // the image inside the email
            sender.send(message);
            log.info("Mail sent to {}: {}", to, subject);
        } catch (Exception e) {
            // Never break the request because of mail
            log.error("Mail to {} failed: {}", to, e.getMessage());
        }
    }

    private static String nameOf(TemplateRequest r) {
        String n = clean(r.getContactName(), 60);
        return n.isBlank() ? "there" : n;
    }

    // single line, limited length (no header tricks in subjects)
    private static String clean(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.replaceAll("[\\r\\n]+", " ").trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
}