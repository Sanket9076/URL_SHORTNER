package com.urlshortener.controller;

import org.springframework.web.util.HtmlUtils;

/**
 * Minimal server-rendered HTML for expired links and the password unlock form.
 * Kept server-side so the redirect flow works without loading the React app.
 */
final class LinkPages {

    private LinkPages() {
    }

    private static String layout(String title, String body) {
        return "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<title>" + HtmlUtils.htmlEscape(title) + "</title>"
                + "<style>body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;"
                + "background:#0f111a;color:#fff;font-family:system-ui,sans-serif}"
                + ".card{background:#161823;border:1px solid #2a2d3e;border-radius:16px;padding:2rem;max-width:380px;width:90%;text-align:center}"
                + "h1{font-size:1.4rem;margin:0 0 .75rem}p{color:#a0a5ba;margin:0 0 1.25rem}"
                + "input{width:100%;box-sizing:border-box;padding:.75rem;border-radius:8px;border:1px solid #2a2d3e;"
                + "background:#0f111a;color:#fff;margin-bottom:1rem}"
                + "button{width:100%;padding:.75rem;border:none;border-radius:8px;background:#9d4edd;color:#fff;font-weight:700;cursor:pointer}"
                + ".err{color:#ff6b6b;font-size:.85rem;margin-bottom:1rem}</style></head>"
                + "<body><div class=\"card\">" + body + "</div></body></html>";
    }

    static String expired(String reason) {
        return layout("Link unavailable",
                "<h1>Link unavailable</h1><p>" + HtmlUtils.htmlEscape(reason) + "</p>");
    }

    static String unlock(String shortCode, boolean invalidAttempt) {
        String safeCode = HtmlUtils.htmlEscape(shortCode);
        String error = invalidAttempt ? "<div class=\"err\">Incorrect password. Try again.</div>" : "";
        return layout("Protected link",
                "<h1>Protected link</h1><p>Enter the password to continue.</p>" + error
                        + "<form method=\"post\" action=\"/" + safeCode + "/unlock\">"
                        + "<input type=\"password\" name=\"password\" placeholder=\"Password\" required autofocus>"
                        + "<button type=\"submit\">Unlock</button></form>");
    }
}
