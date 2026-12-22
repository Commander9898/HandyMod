package de.ja45.handy.erweiterung.messenger.leitung;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Verschlüsselung der Direktverbindung: Beide Seiten tauschen über den Messenger-Server öffentliche X25519-Schlüssel
 * und errechnen daraus denselben geheimen Schlüssel; jedes Paket ist danach mit AES-GCM verschlüsselt und gegen
 * Veränderung geschützt. Je Richtung gibt es einen eigenen Schlüssel.
 */
final class Schluessel {
    /** Kennung, Paketnummer (8) und Prüfsumme (16). */
    static final int ZUSATZ = 1 + 8 + 16;
    private static final byte KENNUNG = (byte) 0xC7;

    private final KeyPair paar;
    private final String anruf;
    private volatile SecretKeySpec hin;
    private volatile SecretKeySpec her;
    private final AtomicLong nummer = new AtomicLong();
    /** Ping und Pong zählen getrennt (oberstes Bit gesetzt), damit sie die Verlust-Messung nicht stören. */
    private final AtomicLong steuerNummer = new AtomicLong(Long.MIN_VALUE);

    Schluessel(String anruf) throws GeneralSecurityException {
        this.anruf = anruf;
        paar = KeyPairGenerator.getInstance("X25519").generateKeyPair();
    }

    byte[] oeffentlich() {
        return paar.getPublic().getEncoded();
    }

    boolean bereit() {
        return hin != null;
    }

    void gegenueber(byte[] fremd) throws GeneralSecurityException {
        KeyAgreement k = KeyAgreement.getInstance("X25519");
        k.init(paar.getPrivate());
        k.doPhase(KeyFactory.getInstance("X25519").generatePublic(new X509EncodedKeySpec(fremd)), true);
        byte[] geheim = k.generateSecret();
        byte[] eigen = oeffentlich();
        her = ableiten(geheim, fremd, eigen);
        hin = ableiten(geheim, eigen, fremd);
    }

    private SecretKeySpec ableiten(byte[] geheim, byte[] von, byte[] an) throws GeneralSecurityException {
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        d.update("HandyMod-Anruf-1".getBytes(StandardCharsets.UTF_8));
        d.update(geheim);
        d.update(anruf.getBytes(StandardCharsets.UTF_8));
        d.update(von);
        d.update(an);
        return new SecretKeySpec(Arrays.copyOf(d.digest(), 16), "AES");
    }

    byte[] zu(byte[] klar, boolean steuerung) throws GeneralSecurityException {
        long n = (steuerung ? steuerNummer : nummer).incrementAndGet();
        byte[] aus = new byte[klar.length + ZUSATZ];
        ByteBuffer.wrap(aus).put(KENNUNG).putLong(n);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, hin, new GCMParameterSpec(128, nonce(n)));
        c.doFinal(klar, 0, klar.length, aus, 9);
        return aus;
    }

    /** Entschlüsselt; null, wenn das Paket nicht von der Gegenstelle ist. */
    byte[] auf(byte[] d, int laenge) {
        SecretKeySpec k = her;
        if (k == null || laenge < ZUSATZ + 1 || d[0] != KENNUNG) {
            return null;
        }
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(128, nonce(nummer(d))));
            return c.doFinal(d, 9, laenge - 9);
        } catch (GeneralSecurityException e) {
            return null;
        }
    }

    static long nummer(byte[] d) {
        return ByteBuffer.wrap(d, 1, 8).getLong();
    }

    private static byte[] nonce(long n) {
        return ByteBuffer.allocate(12).putInt(0).putLong(n).array();
    }
}
