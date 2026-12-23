package de.ja45.handy.erweiterung.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class Mp4KopfTest {
    static byte[] box(String typ, byte[]... inhalt) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int n = 8;
        for (byte[] i : inhalt) {
            n += i.length;
        }
        o.writeBytes(ByteBuffer.allocate(4).putInt(n).array());
        o.writeBytes(typ.getBytes(StandardCharsets.ISO_8859_1));
        for (byte[] i : inhalt) {
            o.writeBytes(i);
        }
        return o.toByteArray();
    }

    static byte[] mvhd(int zeitbasis, int dauer) {
        return box("mvhd", ByteBuffer.allocate(20).putInt(0).putInt(0).putInt(0).putInt(zeitbasis).putInt(dauer).array());
    }

    static byte[] spur(String codec) {
        byte[] stsd = box("stsd", new byte[4], ByteBuffer.allocate(4).putInt(1).array(), box(codec, new byte[20]));
        return box("trak", box("mdia", box("minf", box("stbl", stsd))));
    }

    static byte[] zusammen(byte[]... t) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (byte[] b : t) {
            o.writeBytes(b);
        }
        return o.toByteArray();
    }

    static final byte[] FTYP = box("ftyp", "isom".getBytes(StandardCharsets.ISO_8859_1), new byte[4]);

    @Test
    void kopfVorneLaesstSichDurchreichen() {
        byte[] d = zusammen(FTYP, box("moov", mvhd(1000, 71300), spur("avc1"), spur("mp4a")), box("mdat", new byte[100]));
        Mp4Kopf k = Mp4Kopf.lesen(d, d.length);
        assertEquals(Mp4Kopf.Art.VORNE, k.art());
        assertEquals(71.3, k.dauer(), 0.001);
        assertEquals("[avc1, mp4a]", k.codecs().toString());
        assertTrue(k.umwandeln());
    }

    @Test
    void solangeDerKopfUnvollstaendigIstWirdWeiterGelesen() {
        byte[] d = zusammen(FTYP, box("moov", mvhd(1000, 5000), spur("avc1")), box("mdat", new byte[10]));
        assertEquals(Mp4Kopf.Art.UNKLAR, Mp4Kopf.lesen(d, 4).art());
        assertEquals(Mp4Kopf.Art.UNKLAR, Mp4Kopf.lesen(d, FTYP.length + 30).art());
        assertEquals(Mp4Kopf.Art.VORNE, Mp4Kopf.lesen(d, d.length - 18).art());
    }

    @Test
    void kopfHintenBrauchtDieGanzeDatei() {
        byte[] d = zusammen(FTYP, box("mdat", new byte[100]), box("moov", mvhd(1000, 5000), spur("avc1")));
        assertEquals(Mp4Kopf.Art.HINTEN, Mp4Kopf.lesen(d, d.length).art());
    }

    @Test
    void freieCodecsBleibenUnveraendert() {
        byte[] d = zusammen(FTYP, box("moov", mvhd(600, 600), spur("av01"), spur("Opus")));
        assertFalse(Mp4Kopf.lesen(d, d.length).umwandeln());
        byte[] e = zusammen(FTYP, box("moov", mvhd(600, 600), spur("vp09"), spur("mp4a")));
        assertTrue(Mp4Kopf.lesen(e, e.length).umwandeln());
    }

    @Test
    void anderesFormatUndKaputteGroessen() {
        byte[] webm = {0x1A, 0x45, (byte) 0xDF, (byte) 0xA3, 0, 0, 0, 0, 0, 0, 0, 0};
        assertEquals(Mp4Kopf.Art.FREMD, Mp4Kopf.lesen(webm, webm.length).art());
        byte[] kaputt = zusammen(FTYP, ByteBuffer.allocate(12).putInt(3).put("moov".getBytes(StandardCharsets.ISO_8859_1)).putInt(0).array());
        assertEquals(Mp4Kopf.Art.FREMD, Mp4Kopf.lesen(kaputt, kaputt.length).art());
    }
}
