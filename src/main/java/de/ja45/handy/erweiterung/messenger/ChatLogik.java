package de.ja45.handy.erweiterung.messenger;

import com.google.gson.JsonObject;
import de.ja45.handy.erweiterung.messenger.spiel.BrettSpiel;
import java.util.LinkedHashMap;

/** Was mit einzelnen Nachrichten passiert: antworten, reagieren, löschen, Vorschautexte (ohne Minecraft, gut testbar). */
public final class ChatLogik {
    private ChatLogik() {
    }

    static MessengerDaten.Nachricht finden(MessengerDaten.Chat c, String id) {
        if (id == null) {
            return null;
        }
        for (int i = c.nachrichten.size() - 1; i >= 0; i--) {
            if (id.equals(c.nachrichten.get(i).id)) {
                return c.nachrichten.get(i);
            }
        }
        return null;
    }

    /** Reaktion eintragen ({@code r} leer = zurücknehmen). Liefert true, wenn sich etwas geändert hat. */
    static boolean reagieren(MessengerDaten.Chat c, String id, String von, String r) {
        MessengerDaten.Nachricht n = finden(c, id);
        if (n == null || !n.normal() || von == null) {
            return false;
        }
        if (r == null || r.isEmpty()) {
            boolean weg = n.reaktionen != null && n.reaktionen.remove(von) != null;
            if (n.reaktionen != null && n.reaktionen.isEmpty()) {
                n.reaktionen = null;
            }
            return weg;
        }
        if (Reaktion.von(r) == null) {
            return false; // aus einer neueren Version
        }
        if (n.reaktionen == null) {
            n.reaktionen = new LinkedHashMap<>();
        }
        return !r.equals(n.reaktionen.put(von, r));
    }

    /** Der Absender hat seine Nachricht gelöscht. Nur er selbst darf das – fremde Nachrichten bleiben. */
    static boolean vomAbsenderGeloescht(MessengerDaten.Chat c, String id, String von) {
        MessengerDaten.Nachricht n = finden(c, id);
        if (n == null || n.vonMir || n.geloescht || n.von == null || !n.von.equalsIgnoreCase(von)) {
            return false;
        }
        Relay.dateiWeg("bilder", n.bild);
        Relay.dateiWeg("audio", n.audio);
        if (!n.gesehen && c.ungelesen > 0) {
            c.ungelesen--;
        }
        n.gesehen = true;
        leeren(n);
        return true;
    }

    static void leeren(MessengerDaten.Nachricht n) {
        n.geloescht = true;
        n.text = null;
        n.bild = null;
        n.audio = null;
        n.antwort = null;
        n.reaktionen = null;
        n.ort = null;
        n.spiel = null;
    }

    static MessengerDaten.Antwort antwortAuf(MessengerDaten.Nachricht auf, String ich, String chat) {
        MessengerDaten.Antwort a = new MessengerDaten.Antwort();
        a.id = auf.id;
        a.von = auf.vonMir ? ich : auf.von != null ? auf.von : chat;
        String v = vorschau(auf);
        a.text = v.length() > 100 ? v.substring(0, 100) : v;
        return a;
    }

    /** Eine Zeile, die sagt, was in der Nachricht steht (Mitteilung, Chatliste, Zitat). */
    public static String vorschau(MessengerDaten.Nachricht n) {
        if (n.geloescht) {
            return "Nachricht gelöscht";
        }
        if (n.anruf != null) {
            return anrufText(n);
        }
        if (n.audio != null) {
            return "Sprachnachricht";
        }
        if (n.ort != null) {
            return "Standort" + (n.ort.name == null || n.ort.name.isBlank() ? "" : ": " + n.ort.name);
        }
        if (n.spiel != null) {
            BrettSpiel.Art a = BrettSpiel.Art.von(n.spiel.art);
            return "Spiel: " + (a == null ? "unbekannt" : a.name);
        }
        if (n.text != null) {
            return n.text;
        }
        return n.bild != null ? "Snap" : "";
    }

    static String anrufText(MessengerDaten.Nachricht n) {
        String art = n.video ? "Videoanruf" : "Anruf";
        return switch (n.anruf) {
            case "verpasst" -> n.video ? "Verpasster Videoanruf" : "Verpasster Anruf";
            case "keine_antwort" -> art + " · nicht angenommen";
            default -> art + (n.dauer > 0 ? " · " + ChatZeit.dauer(n.dauer) : "");
        };
    }

    // ------------------------------------------------------------------ Netz

    /** Antwort, Standort und Spiel in die Nachricht an den Server schreiben. */
    static void zusatzSchreiben(MessengerDaten.Nachricht n, JsonObject o) {
        if (n.antwort != null) {
            JsonObject a = new JsonObject();
            a.addProperty("id", n.antwort.id);
            a.addProperty("von", n.antwort.von);
            a.addProperty("text", n.antwort.text);
            o.add("antwort", a);
        }
        if (n.ort != null) {
            JsonObject a = new JsonObject();
            a.addProperty("x", n.ort.x);
            a.addProperty("y", n.ort.y);
            a.addProperty("z", n.ort.z);
            a.addProperty("dim", n.ort.dim);
            a.addProperty("welt", n.ort.welt);
            a.addProperty("name", n.ort.name);
            o.add("ort", a);
        }
        if (n.spiel != null) {
            JsonObject a = new JsonObject();
            a.addProperty("sid", n.spiel.sid);
            a.addProperty("art", n.spiel.art);
            o.add("spiel", a);
        }
    }

    static void zusatzLesen(JsonObject o, MessengerDaten.Nachricht n) {
        if (o.has("antwort") && o.get("antwort").isJsonObject()) {
            JsonObject a = o.getAsJsonObject("antwort");
            n.antwort = new MessengerDaten.Antwort();
            n.antwort.id = Relay.str(a, "id");
            n.antwort.von = Relay.str(a, "von");
            n.antwort.text = Relay.str(a, "text");
        }
        if (o.has("ort") && o.get("ort").isJsonObject()) {
            JsonObject a = o.getAsJsonObject("ort");
            n.ort = new MessengerDaten.Ort();
            n.ort.x = a.get("x").getAsInt();
            n.ort.y = a.get("y").getAsInt();
            n.ort.z = a.get("z").getAsInt();
            n.ort.dim = Relay.str(a, "dim");
            n.ort.welt = Relay.str(a, "welt");
            n.ort.name = Relay.str(a, "name");
        }
        if (o.has("spiel") && o.get("spiel").isJsonObject()) {
            JsonObject a = o.getAsJsonObject("spiel");
            if (Relay.str(a, "sid") != null && Relay.str(a, "art") != null) {
                n.spiel = new MessengerDaten.Einladung();
                n.spiel.sid = Relay.str(a, "sid");
                n.spiel.art = Relay.str(a, "art");
            }
        }
    }
}
