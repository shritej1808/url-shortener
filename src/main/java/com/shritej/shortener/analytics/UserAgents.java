package com.shritej.shortener.analytics;

import java.net.URI;
import java.util.Locale;

/** Deliberately tiny user-agent and referrer classification: good enough for dashboards, no third-party UA database. */
public final class UserAgents {
    private UserAgents() {}

    public static String device(String ua) {
        if (ua == null || ua.isBlank()) return "unknown";
        String u = ua.toLowerCase(Locale.ROOT);
        if (u.matches(".*(bot|crawler|spider|slurp|facebookexternalhit|whatsapp|telegrambot|preview|curl|wget|python-requests|httpclient).*")) return "bot";
        if (u.contains("ipad") || u.contains("tablet") || (u.contains("android") && !u.contains("mobile"))) return "tablet";
        if (u.contains("mobi") || u.contains("iphone") || u.contains("android")) return "mobile";
        return "desktop";
    }

    public static String browser(String ua) {
        if (ua == null) return "other";
        if (ua.contains("Edg/")) return "Edge";
        if (ua.contains("OPR/") || ua.contains("Opera")) return "Opera";
        if (ua.contains("SamsungBrowser")) return "Samsung";
        if (ua.contains("Firefox/")) return "Firefox";
        if (ua.contains("Chrome/") || ua.contains("CriOS/")) return "Chrome";
        if (ua.contains("Safari/")) return "Safari";
        return "other";
    }

    public static String referrerHost(String ref) {
        if (ref == null || ref.isBlank()) return "direct";
        try {
            String h = URI.create(ref).getHost();
            return h == null ? "direct" : h.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        } catch (Exception e) {
            return "direct";
        }
    }
}
