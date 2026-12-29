package com.mosaic.backend.mail;

import com.mosaic.backend.request.TemplateRequest;

final class MailTemplates {

    private static final String RED = "#e94b4b";      // logo coral red
    private static final String PEACH = "#f4c3b5";    // logo peach
    private static final String CREAM = "#f2e9d8";    // logo background
    private static final String FONT = "font-family:Arial,Helvetica,sans-serif;";
    private static final String TEXT = "font-size:15px;line-height:1.6;color:#222222;";

    private MailTemplates() {}

    // ---------- the three emails ----------

    static String received(TemplateRequest r, String name, String siteUrl) {
        String content = p("Hi " + esc(name) + ",")
                + p("Thanks for reaching out to Mosaic. We have your request for <b>"
                    + esc(clip(r.getBusinessType(), 60)) + "</b>, and our team will get back to you "
                    + "within <b>2 working days</b>.")
                + p("Here is what happens next: we read your request, set up the right template for "
                    + "your business, and email you our answer at this address.")
                + p("Your reference number is <b>#" + r.getId() + "</b>, in case you need to mention it.")
                + button(siteUrl, "Visit Mosaic")
                + sign();
        return layout("We received your request. Reply within 2 working days.", content,
                "You are receiving this email because a request was sent on Mosaic with this address. "
                + "If that was not you, you can ignore this email.");
    }

    static String updated(TemplateRequest r, String name, String siteUrl) {
        String what = "request <b>#" + r.getId() + "</b> for <b>" + esc(clip(r.getBusinessType(), 60)) + "</b>";
        String line = switch (r.getStatus()) {
            case "DONE" -> "Good news. Your " + what + " is done.";
            case "IN_PROGRESS" -> "We have started working on your " + what + ".";
            case "REJECTED" -> "We looked at your " + what + ", and we are not able to take it forward right now.";
            default -> "Here is an update on your " + what + ".";
        };
        boolean hasReply = r.getAdminReply() != null && !r.getAdminReply().isBlank();
        String content = p("Hi " + esc(name) + ",")
                + p(line)
                + (hasReply ? p("A note from our team:") + quote(r.getAdminReply()) : "")
                + button(siteUrl, "Open Mosaic")
                + sign();
        return layout("Update on your request #" + r.getId(), content,
                "You are receiving this email because you sent a request on Mosaic. "
                + "You can reply to this email if you have a question.");
    }

    static String team(TemplateRequest r) {
        String who = r.getCompanyId() == null ? "Visitor (no account)" : "Company #" + r.getCompanyId();
        String content = p("A new request just came in.")
                + line("Request", "#" + r.getId() + " (" + r.getKind() + ")")
                + line("From", who)
                + line("Contact", clip(r.getContactName(), 100) + " &lt;" + esc(clip(r.getContactEmail(), 200)) + "&gt;")
                + line("Business", clip(r.getBusinessType(), 100))
                + line("Template", r.getTemplateCode() == null ? "-" : r.getTemplateCode())
                + "<p style=\"margin:18px 0 8px;\"><b>Details</b></p>"
                + quote(r.getDetails())
                + "<p style=\"margin:18px 0 0;font-size:13px;color:#6b625a;\">Reply with "
                + "<span style=\"font-family:Consolas,monospace;\">PATCH /api/admin/template-requests/"
                + r.getId() + "/status</span></p>";
        return layout("New request #" + r.getId() + ": " + clip(r.getBusinessType(), 60), content,
                "Internal alert from Mosaic.");
    }

    // ---------- shared layout: banner, text, small footer ----------

    private static String layout(String preheader, String content, String footer) {
        return "<!DOCTYPE html><html><body style=\"margin:0;padding:0;background:#ffffff;\">"
            + "<div style=\"display:none;max-height:0;overflow:hidden;opacity:0;color:#ffffff;\">"
            + esc(preheader) + "</div>"
            + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\">"
            + "<tr><td align=\"center\" style=\"padding:0 0 28px;\">"
            + "<table role=\"presentation\" width=\"600\" cellpadding=\"0\" cellspacing=\"0\" "
            + "style=\"width:100%;max-width:600px;\">"
            // banner; solid cream behind it in case images are blocked
            + "<tr><td bgcolor=\"" + CREAM + "\" style=\"background:" + CREAM + ";line-height:0;\">"
            + "<img src=\"cid:banner\" width=\"600\" alt=\"Mosaic\" "
            + "style=\"display:block;width:100%;height:auto;border:0;color:#2b2523;" + FONT + "font-size:22px;\"></td></tr>"
            + "<tr><td style=\"padding:28px 24px 4px;" + FONT + TEXT + "\">" + content + "</td></tr>"
            + "<tr><td style=\"padding:14px 24px 0;" + FONT + "font-size:11px;line-height:1.6;color:#8a8077;\">"
            + esc(footer) + "</td></tr>"
            + "</table></td></tr></table></body></html>";
    }

    // ---------- small building blocks ----------

    private static String p(String html) {
        return "<p style=\"margin:0 0 16px;\">" + html + "</p>";
    }

    private static String line(String label, String value) {
        return "<p style=\"margin:0 0 6px;\"><b>" + esc(label) + ":</b> " + value + "</p>";
    }

    private static String sign() {
        return "<p style=\"margin:26px 0 0;\"><b>Team BitBusters</b><br>"
             + "<span style=\"color:#6b625a;\">Mosaic</span></p>";
    }

    private static String quote(String text) {
        return "<div style=\"margin:0 0 16px;padding:2px 0 2px 14px;border-left:3px solid " + PEACH + ";\">"
             + esc(text).replace("\n", "<br>") + "</div>";
    }

    private static String button(String url, String label) {
        if (url == null || !url.matches("https?://[^\\s\"'<>]+")) {
            return "";
        }
        return "<p style=\"margin:22px 0 0;\"><a href=\"" + esc(url) + "\" style=\"display:inline-block;"
            + "background:" + RED + ";color:#ffffff;text-decoration:none;padding:12px 26px;"
            + "border-radius:4px;font-size:15px;font-weight:bold;" + FONT + "\">" + esc(label) + "</a></p>";
    }

    static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String clip(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.replaceAll("[\\r\\n]+", " ").trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
}