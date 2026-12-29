package com.shritej.shortener.core;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/**
 * Only absolute http(s) URLs with a real-looking host. Blocks javascript:/data: schemes, credentials in the URL
 * (classic phishing trick: https://bank.com@evil.example), our own host (redirect loops) and configured blocked domains
 * (other shorteners, used to chain and hide destinations).
 */
public final class UrlValidator {
    private UrlValidator() {}

    public static String check(String raw, String ownHost, List<String> blocked) {
        if (raw == null || raw.isBlank() || raw.length() > 2048) return "URL is required (max 2048 chars)";
        URI u;
        try {
            u = new URI(raw.trim());
        } catch (Exception e) {
            return "Not a valid URL";
        }
        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) return "Only http and https URLs are allowed";
        if (u.getRawUserInfo() != null) return "URLs with embedded credentials are not allowed";
        String host = u.getHost();
        if (host == null || !host.contains(".") && !host.equals("localhost")) return "URL must have a valid host";
        host = host.toLowerCase(Locale.ROOT);
        if (ownHost != null && host.equals(ownHost.toLowerCase(Locale.ROOT))) return "Cannot shorten a link to this shortener";
        if (blocked != null) for (String b : blocked) {
            String d = b.trim().toLowerCase(Locale.ROOT);
            if (!d.isEmpty() && (host.equals(d) || host.endsWith("." + d))) return "Links to " + d + " are not allowed";
        }
        return null;
    }
}
