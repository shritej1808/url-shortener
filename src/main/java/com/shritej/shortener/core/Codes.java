package com.shritej.shortener.core;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Set;

/**
 * Short codes are random base62 strings (62^7 ≈ 3.5 trillion), so they can't be enumerated like sequential ids.
 * Custom aliases: 3-32 chars of [A-Za-z0-9_-], not a reserved word.
 */
public final class Codes {
    private Codes() {}

    public static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final SecureRandom RANDOM = new SecureRandom();
    public static final Set<String> RESERVED = Set.of("api", "actuator", "static", "admin", "index", "favicon.ico", "app.js", "bento.css", "stats", "health");

    public static String random(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) sb.append(ALPHABET.charAt(RANDOM.nextInt(62)));
        return sb.toString();
    }

    public static String base62(long n) {
        if (n == 0) return "0";
        StringBuilder sb = new StringBuilder();
        while (n > 0) {
            sb.append(ALPHABET.charAt((int) (n % 62)));
            n /= 62;
        }
        return sb.reverse().toString();
    }

    public static boolean validAlias(String a) {
        return a != null && a.matches("[A-Za-z0-9_-]{3,32}") && !RESERVED.contains(a.toLowerCase());
    }

    public static String token() {
        byte[] b = new byte[24];
        RANDOM.nextBytes(b);
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    public static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean tokenMatches(String token, String hash) {
        return token != null && hash != null && MessageDigest.isEqual(sha256(token).getBytes(StandardCharsets.UTF_8), hash.getBytes(StandardCharsets.UTF_8));
    }
}
