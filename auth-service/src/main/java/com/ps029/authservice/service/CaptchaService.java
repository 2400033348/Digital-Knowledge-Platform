package com.ps029.authservice.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class CaptchaService {

    private static final long TTL_MS = 3 * 60 * 1000;   // valid for 3 minutes
    private final SecureRandom rnd = new SecureRandom();

    @Value("${app.captcha-secret}")
    private String secret;

    public Map<String, String> create() {
        int a = rnd.nextInt(9) + 1;
        int b = rnd.nextInt(9) + 1;
        boolean plus = rnd.nextBoolean();
        if (!plus && b > a) { int t = a; a = b; b = t; }   // no negative answers
        int answer = plus ? a + b : a - b;

        long expires = System.currentTimeMillis() + TTL_MS;
        String payload = expires + ":" + Long.toHexString(rnd.nextLong());
        String id = b64(payload.getBytes(StandardCharsets.UTF_8))
                + "." + sign(payload + ":" + answer);

        return Map.of("captchaId", id,
                      "question", a + (plus ? " + " : " - ") + b);
    }

    public boolean verify(String captchaId, String answer) {
        if (captchaId == null || answer == null) return false;
        try {
            String[] parts = captchaId.split("\\.");
            if (parts.length != 2) return false;

            String payload = new String(
                    Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
            long expires = Long.parseLong(payload.split(":")[0]);
            if (System.currentTimeMillis() > expires) return false;

            int given = Integer.parseInt(answer.trim());
            String expected = sign(payload + ":" + given);
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    parts[1].getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return b64(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}