package de.ja45.handy.erweiterung.tiktok;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class VideoListeTest {
    static String video(String id) {
        return "{\"id\":\"" + id + "\",\"author\":{\"uniqueId\":\"x\"},\"video\":{\"duration\":71,"
                + "\"playAddr\":\"https://v16.tiktok.com/s/1/video/tos/r/b/" + id + "-h264/?a=1\","
                + "\"downloadAddr\":\"https://v16.tiktok.com/s/1/video/tos/r/b/" + id + "-laden/?a=1\",\"bitrateInfo\":["
                + gear("adapt_1080", "h265_hvc1", 1080, id + "-h265") + "," + gear("normal_540_0", "h264", 576, id + "-h264") + ","
                + gear("lowest_540_0", "h264", 576, id + "-klein") + "]}}";
    }

    private static String gear(String name, String codec, int breite, String datei) {
        return "{\"GearName\":\"" + name + "\",\"CodecType\":\"" + codec + "\",\"Bitrate\":" + (name.startsWith("lowest") ? 400000 : 900000)
                + ",\"PlayAddr\":{\"Width\":" + breite + ",\"DataSize\":\"8000\",\"UrlList\":[\"https://v16.tiktok.com/s/1/video/tos/r/b/" + datei
                + "/?a=1\",\"https://v19.tiktok.com/s/1/video/tos/r/b/" + datei + "/?a=1\"]}}";
    }

    @Test
    void videosAusVerschachtelterAntwort() {
        List<VideoListe.Video> l = VideoListe.lesen("{\"__DEFAULT_SCOPE__\":{\"webapp.foryou.video\":{\"itemList\":[" + video("a") + "," + video("b") + "]}}}");
        assertEquals(2, l.size());
        assertTrue(l.get(0).url().contains("a-h264"), "H.264 mit bester Qualität bis 720: " + l.get(0).url());
        // alle Fassungen gehören zum selben Video, egal welche TikTok am Ende anfordert
        assertTrue(l.get(0).adressen().stream().anyMatch(u -> u.contains("a-h265")));
        assertTrue(l.get(0).adressen().stream().anyMatch(u -> u.contains("a-klein")));
        assertTrue(l.get(0).adressen().stream().anyMatch(u -> u.contains("a-laden")));
    }

    @Test
    void fotosOhneVideoUndMuellWerdenUebergangen() {
        assertTrue(VideoListe.lesen("{\"itemList\":[{\"id\":\"1\",\"video\":{\"playAddr\":\"\"}}]}").isEmpty());
        assertTrue(VideoListe.lesen("kein json").isEmpty());
        assertTrue(VideoListe.lesen("").isEmpty());
        assertTrue(VideoListe.lesen("{\"itemList\":[{\"id\":\"1\",\"video\":{\"playAddr\":\"https://boese.example/x.mp4\"}}]}").isEmpty(),
                "nur Adressen von TikTok");
        assertTrue(VideoListe.lesen("{\"itemList\":[{\"id\":\"1\",\"video\":{\"playAddr\":\"http://v16.tiktok.com/video/tos/a/b/c/\"}}]}").isEmpty(),
                "nur verschlüsselt");
    }

    @Test
    void naechsteVideosInDerReihenfolgeDesFeeds() {
        VideoListe v = new VideoListe();
        v.dazu(VideoListe.lesen("[" + video("a") + "," + video("b") + "]"));
        v.dazu(VideoListe.lesen("[" + video("b") + "," + video("c") + "," + video("d") + "]"));
        assertEquals(List.of("b", "c"), ids(v.nach("https://v19.tiktok.com/neu/9/video/tos/r/b/a-h265/?z=9", 2)));
        assertEquals(List.of("d"), ids(v.nach("https://v19.tiktok.com/neu/9/video/tos/r/b/c-h264/", 2)));
        assertTrue(v.nach("https://v19.tiktok.com/video/tos/r/b/unbekannt/", 2).isEmpty());
        assertEquals(List.of("a", "b"), ids(v.erste(2)));
    }

    @Test
    void nichtUnbegrenzt() {
        VideoListe v = new VideoListe();
        for (int i = 0; i < 900; i++) {
            v.dazu(VideoListe.lesen("[" + video("v" + i) + "]"));
        }
        assertTrue(v.anzahl() <= VideoListe.MAX);
        assertFalse(v.nach("https://v19.tiktok.com/video/tos/r/b/v890-h264/", 2).isEmpty());
        assertTrue(v.nach("https://v19.tiktok.com/video/tos/r/b/v0-h264/", 2).isEmpty());
    }

    private static List<String> ids(List<VideoListe.Video> l) {
        return l.stream().map(VideoListe.Video::id).toList();
    }
}
