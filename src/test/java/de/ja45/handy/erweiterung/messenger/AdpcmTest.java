package de.ja45.handy.erweiterung.messenger;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.messenger.ton.Adpcm;
import org.junit.jupiter.api.Test;

class AdpcmTest {
    @Test
    void sinusUeberstehtKodierung() {
        int n = 16000;
        short[] pcm = new short[n];
        for (int i = 0; i < n; i++) {
            pcm[i] = (short) (Math.sin(i * 2 * Math.PI * 440 / 16000) * 12000);
        }
        Adpcm enc = new Adpcm();
        Adpcm dec = new Adpcm();
        // in Blöcken wie beim Anruf
        short[] aus = new short[n];
        int pos = 0;
        for (int b = 0; b < n; b += 960) {
            short[] blk = java.util.Arrays.copyOfRange(pcm, b, Math.min(n, b + 960));
            byte[] k = enc.kodieren(blk, blk.length);
            assertEquals(blk.length / 2, k.length);
            short[] d = dec.dekodieren(k);
            System.arraycopy(d, 0, aus, pos, d.length);
            pos += d.length;
        }
        double sig = 0;
        double rausch = 0;
        for (int i = 100; i < n; i++) {
            sig += (double) pcm[i] * pcm[i];
            rausch += Math.pow(pcm[i] - aus[i], 2);
        }
        double snr = 10 * Math.log10(sig / rausch);
        assertTrue(snr > 20, "SNR " + snr);
    }
}
