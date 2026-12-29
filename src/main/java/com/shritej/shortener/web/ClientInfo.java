package com.shritej.shortener.web;

import jakarta.servlet.http.HttpServletRequest;

/** Client IP and country, honouring proxy headers only when explicitly trusted (otherwise anyone could spoof them). */
public final class ClientInfo {
    private ClientInfo() {}

    public static String ip(HttpServletRequest r, boolean trustForwarded) {
        if (trustForwarded) {
            String xff = r.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        }
        return r.getRemoteAddr();
    }

    public static String country(HttpServletRequest r, boolean trustForwarded) {
        if (!trustForwarded) return "??";
        for (String h : new String[]{"CF-IPCountry", "CloudFront-Viewer-Country", "X-Country-Code"}) {
            String v = r.getHeader(h);
            if (v != null && v.matches("[A-Za-z]{2}")) return v.toUpperCase();
        }
        return "??";
    }
}
