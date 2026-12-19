package de.ja45.handy.erweiterung.messenger.ton;

import javax.sound.sampled.AudioFormat;

/** Umrechnen zwischen dem internen Format (16 kHz, mono, 60-ms-Blöcke) und dem, was die Soundkarte kann. */
final class Umrechnen {
    static final int RATE = 16000;
    static final int BLOCK = 960;

    private Umrechnen() {
    }

    /** Wie viele Bytes ein 60-ms-Block im Format der Soundkarte hat. */
    static int bytesProBlock(AudioFormat f) {
        int frames = Math.round(f.getSampleRate() * BLOCK / RATE);
        return frames * f.getChannels() * 2;
    }

    /** Ein interner Block (16 kHz mono) mit Lautstärke → Bytes für die Soundkarte (Rate, Kanäle). */
    static byte[] vonBlock(short[] s, float lautstaerke, int rate, int kanaele) {
        int frames = rate == RATE ? s.length : Math.round((long) s.length * rate / (float) RATE);
        byte[] b = new byte[frames * kanaele * 2];
        for (int i = 0; i < frames; i++) {
            float pos = rate == RATE ? i : i * (float) RATE / rate;
            int i0 = Math.min(s.length - 1, (int) pos);
            int i1 = Math.min(s.length - 1, i0 + 1);
            float t = pos - (int) pos;
            int v = Math.round((s[i0] * (1 - t) + s[i1] * t) * lautstaerke);
            v = Math.max(-32768, Math.min(32767, v));
            for (int k = 0; k < kanaele; k++) {
                int o = (i * kanaele + k) * 2;
                b[o] = (byte) v;
                b[o + 1] = (byte) (v >> 8);
            }
        }
        return b;
    }

    /** Bytes von der Soundkarte (Rate, Kanäle) → interner Block mit {@link #BLOCK} Werten (16 kHz mono). */
    static short[] zuBlock(byte[] b, int rate, int kanaele) {
        int frames = b.length / (2 * kanaele);
        float[] mono = new float[frames];
        for (int i = 0; i < frames; i++) {
            int summe = 0;
            for (int k = 0; k < kanaele; k++) {
                int o = (i * kanaele + k) * 2;
                summe += (short) ((b[o] & 0xFF) | (b[o + 1] << 8));
            }
            mono[i] = summe / (float) kanaele;
        }
        short[] s = new short[BLOCK];
        float schritt = rate / (float) RATE;
        for (int i = 0; i < BLOCK; i++) {
            // Mittelwert über den Bereich, der auf diesen Wert fällt (einfacher Tiefpass gegen Klirren)
            int a = Math.min(frames - 1, (int) (i * schritt));
            int e = Math.min(frames, Math.max(a + 1, (int) ((i + 1) * schritt)));
            float sum = 0;
            for (int j = a; j < e; j++) {
                sum += mono[j];
            }
            s[i] = (short) Math.max(-32768, Math.min(32767, Math.round(sum / (e - a))));
        }
        return s;
    }
}
