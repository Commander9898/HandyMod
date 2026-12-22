package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Storys einer Person ansehen: je 5 Sekunden, antippen = weiter. Bei der eigenen Story: wer sie gesehen hat. */
public final class StorySeite implements Seite {
    private static final long DAUER = 5000;
    private final String person;
    private int index;
    private long start;
    private boolean loeschenFrage;
    private long wartetSeit;

    public StorySeite(String person) {
        this.person = person;
    }

    private List<Relay.Story> liste() {
        List<Relay.Story> l = new ArrayList<>();
        for (Relay.Story s : Relay.storys()) {
            if (s.von().equalsIgnoreCase(person)) {
                l.add(0, s); // älteste zuerst
            }
        }
        return l;
    }

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF000000);
        List<Relay.Story> l = liste();
        if (index >= l.size()) {
            HandyIntegration.zurueck();
            return;
        }
        Relay.Story s = l.get(index);
        boolean eigene = person.equalsIgnoreCase(Relay.ich());
        Path p = Relay.storyBild(s.id());
        if (p != null) {
            if (start == 0) {
                start = System.currentTimeMillis();
                if (!eigene) {
                    Relay.storyGesehen(s.id());
                }
                MessengerSeite.GESEHENE_STORYS.add(s.id());
            }
            Bilder.Textur t = Bilder.foto(p);
            if (t != null) {
                Bilder.zeichnen(z, t, z.x, z.y, z.b, z.h, false);
            }
        } else {
            if (wartetSeit == 0) {
                wartetSeit = System.currentTimeMillis();
            }
            boolean lange = System.currentTimeMillis() - wartetSeit > 12_000;
            z.textMitte(lange ? "Story kann nicht geladen werden" : "Lädt …", z.x + z.b / 2, z.y + z.h / 2, Farben.TEXT_GRAU);
            if (lange && !eigene && System.currentTimeMillis() - wartetSeit > 15_000) {
                weiter();
            }
        }
        // Fortschritt oben
        float anteil = start == 0 ? 0 : Math.min(1f, (System.currentTimeMillis() - start) / (float) DAUER);
        int n = l.size();
        float w = (z.b - 12 - (n - 1) * 2) / (float) n;
        for (int i = 0; i < n; i++) {
            float x = z.x + 6 + i * (w + 2);
            z.rund(x, z.y + 15, w, 2, 1f, 0x60FFFFFF);
            float f = i < index ? 1f : i == index ? anteil : 0f;
            z.rund(x, z.y + 15, w * f, 2, 1f, Farben.WEISS);
        }
        Freund fr = Relay.freund(person);
        Bitmoji.kopf(z, fr == null ? null : fr.uuid(), fr == null ? Relay.ichSkin() : fr.skin(), z.x + 8, z.y + 22, 14, 0);
        z.text(eigene ? "Meine Story" : person, z.x + 28, z.y + 22, Farben.WEISS);
        z.textKleinMitte(MessengerSeite.vor(s.zeit()), z.x + 28 + 12, z.y + 32, 0.7f, 0xC0FFFFFF);
        z.text("×", z.x + z.b - 14, z.y + 24, Farben.WEISS);
        z.klickbar(z.x + z.b - 20, z.y + 20, 18, 16, HandyIntegration::zurueck);
        if (s.text() != null) {
            int bh = 16;
            int by = z.y + Math.round(z.h * 0.72f);
            z.rechteck(z.x, by, z.b, bh, 0x99000000);
            z.textMitte(z.gekuerzt(s.text(), z.b - 8), z.x + z.b / 2, by + 4, Farben.WEISS);
        }
        if (eigene) {
            String g = s.gesehen().isEmpty() ? "Noch nicht angesehen" : "👁 " + s.gesehen().size() + ": " + String.join(", ", s.gesehen());
            z.rund(z.x + 6, z.y + z.h - 44, z.b - 12, 16, 8f, 0xB0000000);
            z.text(z.gekuerzt(g, z.b - 24), z.x + 12, z.y + z.h - 40, Farben.WEISS);
            int lb = z.font.width(loeschenFrage ? "Wirklich löschen?" : "Story löschen") + 14;
            z.rund(z.x + (z.b - lb) / 2f, z.y + z.h - 24, lb, 14, 7f, loeschenFrage ? MessengerSeite.ROT : 0xB0303034);
            z.textMitte(loeschenFrage ? "Wirklich löschen?" : "Story löschen", z.x + z.b / 2, z.y + z.h - 21, Farben.WEISS);
            z.klickbar(z.x + (z.b - lb) / 2, z.y + z.h - 24, lb, 14, () -> {
                if (loeschenFrage) {
                    Relay.storyLoeschen(s.id());
                    loeschenFrage = false;
                } else {
                    loeschenFrage = true;
                }
            });
        }
        // Antippen = weiter (bei der eigenen Story bleibt sie stehen)
        z.klickbar(z.x, z.y + 40, z.b, z.h - 90, this::weiter);
        if (!eigene && start != 0 && anteil >= 1f) {
            weiter();
        }
    }

    private void weiter() {
        index++;
        start = 0;
        wartetSeit = 0;
        loeschenFrage = false;
    }
}
