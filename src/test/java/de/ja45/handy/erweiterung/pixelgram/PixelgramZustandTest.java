package de.ja45.handy.erweiterung.pixelgram;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PixelgramZustandTest {
    @BeforeEach
    void leeren() {
        Pixelgram.leeren();
    }

    static JsonObject o(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    static String post(String id, long zeit, int likes, boolean geliked) {
        return "{\"id\":\"" + id + "\",\"von\":\"Anna\",\"uuid\":\"00000000-0000-0000-0000-00000000000a\",\"zeit\":" + zeit
                + ",\"text\":\"Hi\",\"likes\":" + likes + ",\"geliked\":" + geliked + ",\"kommentare\":1,"
                + "\"letzte\":[{\"id\":\"k1\",\"von\":\"Ben\",\"uuid\":\"x\",\"text\":\"Nice\",\"zeit\":3}]}";
    }

    @Test
    void feedSeitenweise() {
        Pixelgram.verarbeiten("pg_feed", o("{\"liste\":[" + post("p3", 3, 0, false) + "," + post("p2", 2, 0, false) + "],\"mehr\":true}"));
        assertTrue(Pixelgram.feedGeladen());
        assertTrue(Pixelgram.feedMehr());
        Pixelgram.verarbeiten("pg_feed", o("{\"vor\":2,\"liste\":[" + post("p1", 1, 0, false) + "],\"mehr\":false}"));
        assertEquals(List.of("p3", "p2", "p1"), Pixelgram.feed().stream().map(Pixelgram.Post::id).toList());
        assertFalse(Pixelgram.feedMehr());
        Pixelgram.Post p = Pixelgram.post("p1");
        assertEquals("Nice", p.letzte().get(0).text());
        assertEquals(new java.util.UUID(0, 0), p.letzte().get(0).uuid(), "kaputte UUID stürzt nicht ab");
        // neu laden ersetzt die Liste
        Pixelgram.verarbeiten("pg_feed", o("{\"liste\":[" + post("p9", 9, 0, false) + "],\"mehr\":false}"));
        assertEquals(List.of("p9"), Pixelgram.feed().stream().map(Pixelgram.Post::id).toList());
    }

    @Test
    void livePostKommtObenDazuUndWegGehtWeg() {
        Pixelgram.verarbeiten("pg_feed", o("{\"liste\":[" + post("p1", 1, 0, false) + "],\"mehr\":false}"));
        Pixelgram.verarbeiten("pg_post", o("{\"post\":" + post("p2", 2, 0, false) + "}"));
        assertEquals("p2", Pixelgram.feed().get(0).id());
        Pixelgram.verarbeiten("pg_post", o("{\"post\":" + post("p2", 2, 5, false) + "}"));
        assertEquals(2, Pixelgram.feed().size(), "Änderung, kein zweiter Eintrag");
        assertEquals(5, Pixelgram.post("p2").likes());
        Pixelgram.verarbeiten("pg_weg", o("{\"id\":\"p2\"}"));
        assertEquals(List.of("p1"), Pixelgram.feed().stream().map(Pixelgram.Post::id).toList());
        assertNull(Pixelgram.post("p2"));
    }

    @Test
    void likeSofortSichtbar() {
        Pixelgram.verarbeiten("pg_feed", o("{\"liste\":[" + post("p1", 1, 4, false) + "],\"mehr\":false}"));
        Pixelgram.liken("p1", true);
        assertEquals(5, Pixelgram.post("p1").likes());
        assertTrue(Pixelgram.post("p1").geliked());
        assertEquals("pg_like", Pixelgram.zuletztGesendet.get("t").getAsString());
        Pixelgram.liken("p1", true);
        assertEquals(5, Pixelgram.post("p1").likes(), "doppelt zählt nicht");
        Pixelgram.liken("p1", false);
        assertEquals(4, Pixelgram.post("p1").likes());
    }

    @Test
    void gemeldetVerschwindetSofort() {
        Pixelgram.verarbeiten("pg_feed", o("{\"liste\":[" + post("p1", 1, 0, false) + "," + post("p0", 0, 0, false) + "],\"mehr\":false}"));
        Pixelgram.melden("p1");
        assertEquals(List.of("p0"), Pixelgram.feed().stream().map(Pixelgram.Post::id).toList());
    }

    @Test
    void profilMitPostsUndBeschreibung() {
        Pixelgram.verarbeiten("pg_profil", o("{\"name\":\"Anna\",\"uuid\":\"00000000-0000-0000-0000-00000000000a\","
                + "\"beschreibung\":\"Redstone\",\"likes\":7,\"posts\":[" + post("p1", 1, 7, false) + "]}"));
        Pixelgram.Profil p = Pixelgram.profil("anna");
        assertEquals("Redstone", p.beschreibung());
        assertEquals(List.of("p1"), p.posts());
        assertEquals(7, p.likes());
        Pixelgram.verarbeiten("pg_post", o("{\"post\":" + post("p2", 2, 0, false) + "}"));
        assertEquals(List.of("p2", "p1"), Pixelgram.profil("ANNA").posts(), "neuer eigener Post erscheint im Profil");
        Pixelgram.verarbeiten("pg_weg", o("{\"id\":\"p1\"}"));
        assertEquals(List.of("p2"), Pixelgram.profil("Anna").posts());
    }

    @Test
    void fehlerWirdGezeigt() {
        Pixelgram.verarbeiten("pg_fehler", o("{\"text\":\"Höchstens 30 Posts pro Tag.\"}"));
        assertEquals("Höchstens 30 Posts pro Tag.", Pixelgram.fehler());
        assertFalse(Pixelgram.postetGerade());
    }

    @Test
    void textWirdGekuerzt() {
        assertNull(Pixelgram.kurz("   ", 10));
        assertEquals("abc", Pixelgram.kurz("  abc ", 10));
        assertEquals(300, Pixelgram.kurz("x".repeat(500), Pixelgram.MAX_TEXT).length());
    }
}
