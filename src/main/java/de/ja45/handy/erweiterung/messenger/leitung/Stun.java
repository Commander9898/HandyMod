package de.ja45.handy.erweiterung.messenger.leitung;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** Fragt einen STUN-Server: „Unter welcher Adresse siehst du mich?“ (RFC 5389, nur das Nötige). */
final class Stun {
    /** Öffentliche, kostenlose Server; sie sehen nur diese eine Anfrage, nie den Anruf selbst. */
    static final String[] SERVER = {"stun.l.google.com:19302", "stun.cloudflare.com:3478"};
    private static final int COOKIE = 0x2112A442;

    private Stun() {
    }

    static byte[] anfrage(byte[] kennung) {
        return ByteBuffer.allocate(20).putShort((short) 1).putShort((short) 0).putInt(COOKIE).put(kennung, 0, 12).array();
    }

    /** Die eigene Adresse aus einer Antwort; null, wenn es keine passende Antwort ist. */
    static InetSocketAddress antwort(byte[] d, int laenge, byte[] kennung) {
        if (laenge < 20 || d[0] != 1 || d[1] != 1) {
            return null;
        }
        ByteBuffer b = ByteBuffer.wrap(d, 0, laenge);
        b.position(4);
        if (b.getInt() != COOKIE || !Arrays.equals(Arrays.copyOfRange(d, 8, 20), Arrays.copyOf(kennung, 12))) {
            return null;
        }
        b.position(20);
        while (b.remaining() >= 4) {
            int art = b.getShort() & 0xFFFF;
            int l = b.getShort() & 0xFFFF;
            if (l > b.remaining()) {
                return null;
            }
            int ab = b.position();
            if ((art == 0x0020 || art == 0x0001) && l >= 8) {
                int familie = d[ab + 1];
                int port = (d[ab + 2] & 255) << 8 | d[ab + 3] & 255;
                byte[] ip = Arrays.copyOfRange(d, ab + 4, ab + (familie == 2 ? Math.min(20, l) : 8));
                if (art == 0x0020) {
                    port ^= COOKIE >>> 16;
                    for (int i = 0; i < ip.length; i++) {
                        ip[i] ^= d[4 + i];
                    }
                }
                try {
                    return new InetSocketAddress(InetAddress.getByAddress(ip), port);
                } catch (UnknownHostException e) {
                    return null;
                }
            }
            b.position(Math.min(b.limit(), ab + (l + 3 & ~3)));
        }
        return null;
    }
}
