package com.mosaic.backend.mail;

import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeUtility;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A JavaMailSender that sends through Brevo's web API (HTTPS) instead of SMTP, because Railway blocks
 * SMTP ports. The rest of the app keeps using JavaMailSender exactly as before.
 */
public class BrevoMailSender extends JavaMailSenderImpl {

    private final RestClient client;
    private final String apiKey;
    private final String bannerUrl;

    public BrevoMailSender(String apiKey, String bannerUrl) {
        this.apiKey = apiKey;
        this.bannerUrl = bannerUrl == null ? "" : bannerUrl.trim();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.client = RestClient.builder().baseUrl("https://api.brevo.com").requestFactory(factory).build();
    }

    @Override
    protected void doSend(MimeMessage[] mimeMessages, Object[] originalMessages) throws MailException {
        for (MimeMessage message : mimeMessages) {
            try {
                client.post().uri("/v3/smtp/email")
                        .header("api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(toPayload(message))
                        .retrieve()
                        .toBodilessEntity();
            } catch (RestClientResponseException e) {
                throw new MailSendException("Brevo answered " + e.getStatusCode().value() + ": "
                        + trim(e.getResponseBodyAsString()));
            } catch (Exception e) {
                throw new MailSendException("Brevo send failed: " + e.getMessage(), e);
            }
        }
    }

    private Map<String, Object> toPayload(MimeMessage m) throws Exception {
        m.saveChanges();
        Parts parts = new Parts();
        collect(m, parts);

        Map<String, Object> payload = new LinkedHashMap<>();
        InternetAddress from = (InternetAddress) m.getFrom()[0];
        Map<String, Object> sender = new LinkedHashMap<>();
        sender.put("email", from.getAddress());
        if (from.getPersonal() != null) {
            sender.put("name", from.getPersonal());
        }
        payload.put("sender", sender);

        List<Map<String, Object>> to = new ArrayList<>();
        for (jakarta.mail.Address a : m.getRecipients(Message.RecipientType.TO)) {
            to.add(Map.of("email", ((InternetAddress) a).getAddress()));
        }
        payload.put("to", to);
        payload.put("subject", m.getSubject());

        if (parts.html != null) {
            payload.put("htmlContent", fixBanner(parts.html));
        }
        if (parts.text != null) {
            payload.put("textContent", parts.text);
        }
        if (!parts.attachments.isEmpty()) {
            payload.put("attachment", parts.attachments);
        }
        return payload;
    }

    // The banner was sent inside the email (cid:banner). Through the API it must be a normal web address.
    private String fixBanner(String html) {
        if (!bannerUrl.isEmpty()) {
            return html.replace("cid:banner", bannerUrl);
        }
        return html.replaceAll("(?is)<img[^>]*cid:banner[^>]*>", "");
    }

    private void collect(Part part, Parts out) throws Exception {
        if (part.isMimeType("multipart/*")) {
            Multipart mp = (Multipart) part.getContent();
            for (int i = 0; i < mp.getCount(); i++) {
                collect(mp.getBodyPart(i), out);
            }
            return;
        }
        if (Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) {
            Map<String, Object> file = new LinkedHashMap<>();
            String name = part.getFileName() == null ? "file" : MimeUtility.decodeText(part.getFileName());
            file.put("name", name);
            file.put("content", Base64.getEncoder().encodeToString(part.getInputStream().readAllBytes()));
            out.attachments.add(file);
        } else if (part.isMimeType("text/plain") && out.text == null) {
            out.text = String.valueOf(part.getContent());
        } else if (part.isMimeType("text/html") && out.html == null) {
            out.html = String.valueOf(part.getContent());
        }
        // inline images are not sent, the banner is replaced by its web address above
    }

    private static String trim(String s) {
        return s == null ? "" : (s.length() > 300 ? s.substring(0, 300) : s);
    }

    private static class Parts {
        String text;
        String html;
        final List<Map<String, Object>> attachments = new ArrayList<>();
    }
}