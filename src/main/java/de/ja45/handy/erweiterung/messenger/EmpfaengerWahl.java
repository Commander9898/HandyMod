package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.LinkedHashSet;
import java.util.Set;

/** Das „Senden an …“-Blatt (Meine Story, Pixelgram, Gruppen, Freunde) für Fotos aus Kamera und Galerie. */
final class EmpfaengerWahl {
    interface Senden {
        void senden(Set<String> an, boolean story);
    }

    final Set<String> empfaenger = new LinkedHashSet<>();
    boolean story;
    private final de.ja45.handy.erweiterung.ui.Rollbereich rolle = new de.ja45.handy.erweiterung.ui.Rollbereich();

    boolean rad(double delta) {
        return rolle.rad(delta);
    }

    EmpfaengerWahl(String vorausgewaehlt) {
        if (vorausgewaehlt != null) {
            empfaenger.add(vorausgewaehlt);
        }
    }

    void zeichnen(Zeichner z, Runnable abbrechen, Senden senden, Runnable alsPost) {
        int x = z.x + 6;
        int b = z.b - 12;
        int h = Math.min(z.h - 70, 60 + Math.max(1, Relay.freunde().size() + Relay.gruppen().size()) * 20 + 30);
        int y = z.y + z.h - h - 4;
        // Tippen neben das Blatt schließt es
        z.klickbar(z.x, z.y + 30, z.b, y - z.y - 30, abbrechen);
        z.rund(x, y, b, h, 12f, 0xF2FFFFFF);
        z.klickbar(x, y, b, h, () -> {
        });
        z.text("Senden an …", x + 10, y + 8, 0xFF16191C);
        // Rollbar (Mausrad): bei vielen Freunden sind sonst die unteren nicht erreichbar
        int oben = y + 20;
        int ry = rolle.beginnen(z, oben, y + h - 28) - 2;
        zeile(z, x, ry, b, "Meine Story", story, null, null, () -> story = !story);
        ry += 20;
        // Pixelgram: eigener Weg mit Bildtext, deshalb kein Haken, sondern direkt weiter
        z.kreis(x + 19, ry + 9, 7f, 0xFFE1306C);
        z.textMitte("▣", x + 19, ry + 5, Farben.WEISS);
        z.text("Als Pixelgram-Post", x + 32, ry + 5, 0xFF16191C);
        z.textRechts("›", x + b - 10, ry + 5, 0xFF8E8E93);
        rolle.klickbar(z, x, ry, b, 20, alsPost);
        ry += 20;
        for (Relay.Gruppe g : Relay.gruppen()) {
            String k = "#" + g.id();
            if (rolle.sichtbar(ry, 20)) {
                ChatSeite.gruppenBild(z, g, x + 12, ry + 2, 14);
                z.text(z.gekuerzt(g.name(), b - 70), x + 32, ry + 5, 0xFF16191C);
                haken(z, x + b - 16, ry + 9, empfaenger.contains(k));
                rolle.klickbar(z, x, ry, b, 20, () -> umschalten(k));
            }
            ry += 20;
        }
        for (Freund f : Relay.freunde()) {
            if (rolle.sichtbar(ry, 20)) {
                zeile(z, x, ry, b, f.name(), empfaenger.contains(f.name()), f, f.skin(), () -> umschalten(f.name()));
            }
            ry += 20;
        }
        if (Relay.freunde().isEmpty()) {
            z.text(Relay.angemeldet() ? "Noch keine Freunde." : "Nicht verbunden.", x + 12, ry + 4, 0xFF8E8E93);
            ry += 16;
        }
        rolle.beenden(z, ry);
        boolean bereit = story || !empfaenger.isEmpty();
        int by = y + h - 26;
        z.rund(x + 8, by, 50, 20, 10f, 0xFFE5E5EA);
        z.textMitte("Abbr.", x + 33, by + 6, 0xFF16191C);
        z.klickbar(x + 8, by, 50, 20, abbrechen);
        z.rund(x + 62, by, b - 70, 20, 10f, bereit ? MessengerSeite.BLAU : 0xFFB0D8F0);
        z.textMitte("Senden ➤", x + 62 + (b - 70) / 2, by + 6, Farben.WEISS);
        if (bereit) {
            z.klickbar(x + 62, by, b - 70, 20, () -> senden.senden(new LinkedHashSet<>(empfaenger), story));
        }
    }

    private void umschalten(String k) {
        if (!empfaenger.remove(k)) {
            empfaenger.add(k);
        }
    }

    private static void haken(Zeichner z, int cx, int cy, boolean an) {
        z.kreis(cx, cy, 6f, an ? MessengerSeite.BLAU : 0xFFD8D8DC);
        if (an) {
            z.textMitte("✔", cx, cy - 4, Farben.WEISS);
        } else {
            z.kreis(cx, cy, 4.8f, Farben.WEISS);
        }
    }

    private void zeile(Zeichner z, int x, int y, int b, String name, boolean an, Freund f, String skin, Runnable aktion) {
        if (f != null) {
            Bitmoji.kopf(z, f.uuid(), skin, x + 12, y + 2, 14, 0);
        } else {
            z.kreis(x + 19, y + 9, 7f, MessengerSeite.LILA);
            z.textMitte("+", x + 19, y + 5, Farben.WEISS);
        }
        String angezeigt = z.gekuerzt(name, b - 96);
        z.text(angezeigt, x + 32, y + 5, 0xFF16191C);
        if (f != null) {
            Flammen.anzeigen(z, f.name(), x + 32 + z.font.width(angezeigt) + 4, y + 5, 0xFF16191C);
        }
        haken(z, x + b - 16, y + 9, an);
        rolle.klickbar(z, x, y, b, 20, aktion);
    }
}
