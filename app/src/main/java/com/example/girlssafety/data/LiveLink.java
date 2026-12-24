package com.example.girlssafety.data;

import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The secret behind a live map link. It is only ever in the link, after the "#", which browsers do not send to any
 * server. The address of the document and the key that opens it are both made from it, so the database holds
 * positions it cannot read. firebase/hosting/live/live.js does the same in the browser.
 */
public final class LiveLink {
    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    /** 22 characters out of 62 are 131 bits: not guessable. Letters and digits only, so phones recognise the link. */
    static final int SECRET_LENGTH = 22;
    private static final int IV_BYTES = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    private LiveLink() {
    }

    static String newSecret() {
        StringBuilder out = new StringBuilder();
        while (out.length() < SECRET_LENGTH) out.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        return out.toString();
    }

    /** Where the position is stored. Says nothing about the secret. */
    static String documentId(String secret) {
        StringBuilder hex = new StringBuilder();
        for (byte b : Arrays.copyOf(hash("id:" + secret), 16)) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    /** @param person which contact this link is for, so their "I have seen this" can be told apart; -1 for nobody */
    static String url(String base, String secret, int person) {
        return base + "#" + secret + (person < 0 ? "" : "-" + person);
    }

    /** @param fix the position, or null while there is none yet */
    static String seal(String secret, String name, Fix fix, long now, int battery, boolean sos) {
        try {
            JSONObject content = new JSONObject().put("name", name).put("sos", sos).put("battery", battery);
            if (fix != null) {
                content.put("lat", fix.latitude).put("lng", fix.longitude)
                        .put("accuracy", Math.round(fix.accuracyMeters))
                        // An age instead of a time: the clock of this phone may be wrong.
                        .put("age", Math.max(0, now - fix.timeMs) / 1000);
            }
            byte[] iv = new byte[IV_BYTES];
            RANDOM.nextBytes(iv);
            byte[] sealed = cipher(Cipher.ENCRYPT_MODE, secret, iv)
                    .doFinal(content.toString().getBytes(StandardCharsets.UTF_8));
            byte[] out = Arrays.copyOf(iv, iv.length + sealed.length);
            System.arraycopy(sealed, 0, out, iv.length, sealed.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (JSONException | GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    static JSONObject open(String secret, String data) throws GeneralSecurityException, JSONException {
        byte[] raw = Base64.getDecoder().decode(data);
        byte[] plain = cipher(Cipher.DECRYPT_MODE, secret, Arrays.copyOf(raw, IV_BYTES))
                .doFinal(raw, IV_BYTES, raw.length - IV_BYTES);
        return new JSONObject(new String(plain, StandardCharsets.UTF_8));
    }

    private static Cipher cipher(int mode, String secret, byte[] iv) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(hash("key:" + secret), "AES"), new GCMParameterSpec(128, iv));
        return cipher;
    }

    private static byte[] hash(String text) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
