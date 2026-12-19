package de.ja45.handy.erweiterung.messenger.ton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javax.sound.sampled.AudioFormat;
import org.junit.jupiter.api.Test;

class UmrechnenTest {
    private static short[] sinus(int n, double hz, int rate) {
        short[] s = new short[n];
        for (int i = 0; i < n; i++) {
            s[i] = (short) (Math.sin(i * 2 * Math.PI * hz / rate) * 10000);
        }
        return s;
    }

    @Test
    void sechzehnKiloHertzMonoBleibtGleich() {
        short[] s = sinus(960, 440, 16000);
        byte[] b = Umrechnen.vonBlock(s, 1f, 16000, 1);
        short[] z = Umrechnen.zuBlock(b, 16000, 1);
        for (int i = 0; i < s.length; i++) {
            assertEquals(s[i], z[i]);
        }
    }

    @Test
    void hinUndZurueckUeber48kStereo() {
        short[] s = sinus(960, 440, 16000);
        byte[] b = Umrechnen.vonBlock(s, 1f, 48000, 2);
        assertEquals(Umrechnen.bytesProBlock(new AudioFormat(48000, 16, 2, true, false)), b.length);
        short[] z = Umrechnen.zuBlock(b, 48000, 2);
        double fehler = 0;
        for (int i = 2; i < s.length - 2; i++) {
            fehler = Math.max(fehler, Math.abs(s[i] - z[i]));
        }
        assertTrue(fehler < 800, "Abweichung " + fehler);
    }

    @Test
    void vierundvierzigEinsErgibtVolleBloecke() {
        AudioFormat f = new AudioFormat(44100, 16, 1, true, false);
        byte[] roh = Umrechnen.vonBlock(sinus(960, 300, 16000), 1f, 44100, 1);
        assertEquals(Umrechnen.bytesProBlock(f), roh.length);
        assertEquals(960, Umrechnen.zuBlock(roh, 44100, 1).length);
    }
}
