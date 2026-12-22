package de.ja45.handy.erweiterung.messenger;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatLogikTest {
    private static MessengerDaten.Nachricht text(String id, String von, String t) {
        MessengerDaten.Nachricht n = new MessengerDaten.Nachricht();
        n.id = id;
        n.von = von;
        n.vonMir = von == null;
        n.text = t;
        return n;
    }

    private static MessengerDaten.Chat chat(MessengerDaten.Nachricht... l) {
        MessengerDaten.Chat c = new MessengerDaten.Chat();
        c.name = "Lena";
        c.nachrichten.addAll(List.of(l));
        return c;
    }

    @Test
    void reagierenAendernZuruecknehmen() {
        MessengerDaten.Chat c = chat(text("a", "Lena", "hi"));
        assertTrue(ChatLogik.reagieren(c, "a", "Ich", "herz"));
        assertFalse(ChatLogik.reagieren(c, "a", "Ich", "herz"), "nichts geändert");
        assertTrue(ChatLogik.reagieren(c, "a", "Ich", "lachen"));
        assertEquals("lachen", c.nachrichten.get(0).reaktionen.get("Ich"));
        assertFalse(ChatLogik.reagieren(c, "a", "Ich", "gibtsnicht"));
        assertTrue(ChatLogik.reagieren(c, "a", "Ich", ""));
        assertNull(c.nachrichten.get(0).reaktionen);
        assertFalse(ChatLogik.reagieren(c, "weg", "Ich", "herz"));
    }

    @Test
    void nurDerAbsenderKannLoeschen() {
        MessengerDaten.Chat c = chat(text("a", "Lena", "geheim"), text("b", null, "meins"));
        c.ungelesen = 1;
        assertFalse(ChatLogik.vomAbsenderGeloescht(c, "a", "Tom"));
        assertFalse(ChatLogik.vomAbsenderGeloescht(c, "b", "Lena"));
        assertTrue(ChatLogik.vomAbsenderGeloescht(c, "a", "lena"));
        assertTrue(c.nachrichten.get(0).geloescht);
        assertNull(c.nachrichten.get(0).text);
        assertEquals(0, c.ungelesen);
        assertEquals("Nachricht gelöscht", ChatLogik.vorschau(c.nachrichten.get(0)));
    }

    @Test
    void antwortUndOrtUeberDasNetz() {
        MessengerDaten.Nachricht n = text("x", null, "ja!");
        n.antwort = ChatLogik.antwortAuf(text("a", "Lena", "z".repeat(300)), "Ich", "Lena");
        assertEquals(100, n.antwort.text.length());
        n.ort = new MessengerDaten.Ort();
        n.ort.x = -120;
        n.ort.y = 64;
        n.ort.z = 3000;
        n.ort.dim = "minecraft:overworld";
        n.ort.name = "Dorf";
        JsonObject o = new JsonObject();
        ChatLogik.zusatzSchreiben(n, o);
        MessengerDaten.Nachricht m = new MessengerDaten.Nachricht();
        ChatLogik.zusatzLesen(o, m);
        assertEquals("Lena", m.antwort.von);
        assertEquals(-120, m.ort.x);
        assertEquals("Dorf", m.ort.name);
        assertEquals("Standort: Dorf", ChatLogik.vorschau(m));
    }

    @Test
    void anruflisteNeuesteZuerst() {
        MessengerDaten d = new MessengerDaten();
        MessengerDaten.Nachricht a = text("1", "Lena", null);
        a.anruf = "verpasst";
        a.zeit = 1000;
        MessengerDaten.Nachricht b = text("2", null, null);
        b.anruf = "aus";
        b.dauer = 62_000;
        b.zeit = 2000;
        d.chats.put("lena", chat(a, text("3", "Lena", "hallo"), b));
        assertEquals(List.of("2", "1"), AnrufListeSeite.eintraege(d, false).stream().map(e -> e.n().id).toList());
        assertEquals(List.of("1"), AnrufListeSeite.eintraege(d, true).stream().map(e -> e.n().id).toList());
        assertEquals("Verpasster Anruf", ChatLogik.vorschau(a));
        assertEquals("Anruf · 1:02", ChatLogik.vorschau(b));
    }

    @Test
    void datumsUeberschriften() {
        ZoneId z = ZoneId.of("Europe/Berlin");
        long jetzt = ZonedDateTime.of(2026, 12, 22, 0, 30, 0, 0, z).toInstant().toEpochMilli();
        assertEquals("Heute", ChatZeit.tag(jetzt - 20 * 60_000, jetzt, z));
        assertEquals("Gestern", ChatZeit.tag(jetzt - 40 * 60_000, jetzt, z));
        assertTrue(ChatZeit.tag(jetzt - 5L * 86_400_000, jetzt, z).contains("17. Dez"));
        assertTrue(ChatZeit.tag(jetzt - 400L * 86_400_000, jetzt, z).endsWith("2025"));
        assertEquals("0:30", ChatZeit.uhrzeit(jetzt, z));
        assertEquals("1:02:03", ChatZeit.dauer(3_723_000));
    }
}
