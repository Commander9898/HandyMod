package de.ja45.handy.erweiterung.messenger.ton;

/**
 * IMA-ADPCM: 16-Bit-PCM auf 4 Bit pro Abtastwert (1/4 der Datenmenge). Reicht für Sprache und braucht keine
 * native Bibliothek. Ein Kodierer/Dekodierer hält seinen Zustand über mehrere Blöcke hinweg.
 */
public final class Adpcm {
    private static final int[] INDEX = {-1, -1, -1, -1, 2, 4, 6, 8, -1, -1, -1, -1, 2, 4, 6, 8};
    private static final int[] SCHRITT = {7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45, 50, 55, 60, 66, 73,
            80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408, 449, 494, 544, 598, 658, 724, 796, 876,
            963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484,
            7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899, 15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767};

    private int wert;
    private int index;

    /** Kodiert {@code n} Abtastwerte zu n/2 Bytes (n gerade). */
    public byte[] kodieren(short[] pcm, int n) {
        byte[] aus = new byte[(n + 1) / 2];
        for (int i = 0; i < n; i++) {
            int code = codeFuer(pcm[i]);
            if ((i & 1) == 0) {
                aus[i >> 1] = (byte) code;
            } else {
                aus[i >> 1] |= (byte) (code << 4);
            }
        }
        return aus;
    }

    private int codeFuer(int probe) {
        int schritt = SCHRITT[index];
        int diff = probe - wert;
        int code = 0;
        if (diff < 0) {
            code = 8;
            diff = -diff;
        }
        int delta = schritt >> 3;
        if (diff >= schritt) {
            code |= 4;
            diff -= schritt;
            delta += schritt;
        }
        schritt >>= 1;
        if (diff >= schritt) {
            code |= 2;
            diff -= schritt;
            delta += schritt;
        }
        schritt >>= 1;
        if (diff >= schritt) {
            code |= 1;
            delta += schritt;
        }
        wert += (code & 8) != 0 ? -delta : delta;
        wert = Math.max(-32768, Math.min(32767, wert));
        index = Math.max(0, Math.min(88, index + INDEX[code]));
        return code;
    }

    /** Dekodiert alle Bytes zu 2 Abtastwerten je Byte. */
    public short[] dekodieren(byte[] daten) {
        short[] aus = new short[daten.length * 2];
        for (int i = 0; i < daten.length; i++) {
            aus[2 * i] = (short) schritt(daten[i] & 0x0F);
            aus[2 * i + 1] = (short) schritt((daten[i] >> 4) & 0x0F);
        }
        return aus;
    }

    private int schritt(int code) {
        int schritt = SCHRITT[index];
        int delta = schritt >> 3;
        if ((code & 4) != 0) {
            delta += schritt;
        }
        if ((code & 2) != 0) {
            delta += schritt >> 1;
        }
        if ((code & 1) != 0) {
            delta += schritt >> 2;
        }
        wert += (code & 8) != 0 ? -delta : delta;
        wert = Math.max(-32768, Math.min(32767, wert));
        index = Math.max(0, Math.min(88, index + INDEX[code]));
        return wert;
    }
}
