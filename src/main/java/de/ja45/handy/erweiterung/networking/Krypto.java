package de.ja45.handy.erweiterung.networking;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Kleine Krypto-Hilfen (nur JDK, keine Abhängigkeiten).
 *
 * Wichtig: Das schützt gegen gefälschte und wiederholte Family-Link-Nachrichten anderer Spieler.
 * Es ist KEIN Schutz gegen den Server-Betreiber, der private Nachrichten mitlesen kann.
 */
public final class Krypto {
    public static final SecureRandom ZUFALL = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();
    private static final byte[] EINLADUNGS_SALZ = "FamilyLink-Einladung-v1".getBytes(StandardCharsets.UTF_8);

    private Krypto() {
    }

    public static byte[] hmac(byte[] schluessel, String daten) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(schluessel, "HmacSHA256"));
            return mac.doFinal(daten.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 nicht verfügbar", e);
        }
    }

    /** 16 Byte HMAC als 22 Zeichen Base64url ohne Auffüllung. */
    public static String signatur(byte[] schluessel, String daten) {
        byte[] voll = hmac(schluessel, daten);
        byte[] kurz = new byte[16];
        System.arraycopy(voll, 0, kurz, 0, 16);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(kurz);
    }

    public static boolean signaturPasst(byte[] schluessel, String daten, String signatur) {
        if (signatur == null) {
            return false;
        }
        byte[] a = signatur(schluessel, daten).getBytes(StandardCharsets.US_ASCII);
        byte[] b = signatur.getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(a, b);
    }

    public static byte[] zufallsBytes(int anzahl) {
        byte[] b = new byte[anzahl];
        ZUFALL.nextBytes(b);
        return b;
    }

    /** Neuer 128-Bit-Verbindungsschlüssel als Hex. */
    public static String neuerSchluessel() {
        return HEX.formatHex(zufallsBytes(16));
    }

    public static byte[] ausHex(String hex) {
        return HEX.parseHex(hex);
    }

    public static String zuHex(byte[] b) {
        return HEX.formatHex(b);
    }

    public static boolean istSchluessel(String hex) {
        return hex != null && hex.matches("[0-9a-f]{32}");
    }

    /** Leitet aus einem (normalisierten) Einladungscode einen Schlüssel ab. */
    public static byte[] einladungsSchluessel(String normalisierterCode) {
        return hmac(EINLADUNGS_SALZ, normalisierterCode);
    }

    /** XOR von 16 Byte Daten mit einem aus Schlüssel und Kontext abgeleiteten Block. */
    public static byte[] xorBlock(byte[] schluessel, String kontext, byte[] daten) {
        byte[] block = hmac(schluessel, "block|" + kontext);
        byte[] r = new byte[daten.length];
        for (int i = 0; i < daten.length; i++) {
            r[i] = (byte) (daten[i] ^ block[i % block.length]);
        }
        return r;
    }
}
