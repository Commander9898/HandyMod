package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Gruppenanruf-Bildschirm: Kacheln für alle Teilnehmer (Video oder Kopf), grüner Rand beim Sprechen,
 * Stumm-Symbol, Antippen holt eine Kachel groß (wie bei Discord/WhatsApp). Unten: Stumm, Kamera, Drehen, Auflegen.
 */
public final class GruppenAnrufSeite implements Seite {
    private static final int GRUEN = 0xFF30D158;
    /** Name der groß gezeigten Person (null = Raster). */
    private String fokus;
    private long endeGesehen;
    private final TeilenFrage teilen = new TeilenFrage();

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    /** Für Tests. */
    public String fokus() {
        return fokus;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        AnrufRueckkehr.merken(anzeige);
        GruppenAnruf.Zustand st = GruppenAnruf.zustand();
        hintergrund(z);
        if (st == GruppenAnruf.Zustand.KLINGELT) {
            klingeln(z);
            return;
        }
        if (st == GruppenAnruf.Zustand.KEINER) {
            vorbei(z);
            return;
        }
        GruppenAnruf.videoTick();
        // Kopf: Gruppe · Dauer · Anzahl
        List<GruppenAnruf.Teilnehmer> andere = GruppenAnruf.andere();
        String kopf = (GruppenAnruf.gruppenName() == null ? "Gruppe" : GruppenAnruf.gruppenName()) + " · "
                + AnrufSeite.zeit(GruppenAnruf.dauerMs()) + " · " + (andere.size() + 1) + " dabei";
        int kb = Math.min(z.b - 12, z.font.width(kopf) + 14);
        z.rund(z.x + (z.b - kb) / 2, z.y + 18, kb, 13, 6.5f, 0x90000000);
        z.textMitte(z.gekuerzt(kopf, kb - 10), z.x + z.b / 2, z.y + 21, Farben.WEISS);

        int oben = z.y + 34;
        int unten = z.y + z.h - 64;
        List<Kachel> kacheln = new ArrayList<>();
        kacheln.add(new Kachel(null, true));
        for (GruppenAnruf.Teilnehmer t : andere) {
            kacheln.add(new Kachel(t, false));
        }
        if (fokus != null && kacheln.stream().noneMatch(k -> fokus.equalsIgnoreCase(k.name()))) {
            fokus = null;
        }
        if (fokus != null) {
            // Große Kachel + kleine Leiste darunter
            int leiste = Math.max(34, (unten - oben) / 5);
            Kachel gross = kacheln.stream().filter(k -> fokus.equalsIgnoreCase(k.name())).findFirst().orElse(kacheln.get(0));
            kachel(z, gross, z.x + 4, oben, z.b - 8, unten - oben - leiste - 4, true);
            List<Kachel> rest = new ArrayList<>(kacheln);
            rest.remove(gross);
            int n = Math.max(1, rest.size());
            int kw = Math.min(leiste * 3 / 4, (z.b - 8 - (n - 1) * 3) / n);
            int lx = z.x + (z.b - (n * kw + (n - 1) * 3)) / 2;
            for (Kachel k : rest) {
                kachel(z, k, lx, unten - leiste, kw, leiste, false);
                lx += kw + 3;
            }
        } else {
            int n = kacheln.size();
            int spalten = n <= 2 ? 1 : 2;
            int zeilen = (n + spalten - 1) / spalten;
            int abstand = 3;
            int kw = (z.b - 8 - (spalten - 1) * abstand) / spalten;
            int kh = (unten - oben - (zeilen - 1) * abstand) / zeilen;
            for (int i = 0; i < n; i++) {
                int sp = i % spalten;
                int ze = i / spalten;
                int kx = z.x + 4 + sp * (kw + abstand);
                // ungerade letzte Kachel mittig
                if (spalten == 2 && i == n - 1 && n % 2 == 1) {
                    kx = z.x + 4 + (z.b - 8 - kw) / 2;
                }
                kachel(z, kacheln.get(i), kx, oben + ze * (kh + abstand), kw, kh, n <= 2);
            }
        }
        if (andere.isEmpty()) {
            String m = GruppenAnruf.meldung() == null ? "Warte auf die anderen …" : GruppenAnruf.meldung();
            z.rund(z.x + 10, unten - 22, z.b - 20, 16, 8f, 0xB0000000);
            z.textMitte(z.gekuerzt(m, z.b - 30), z.x + z.b / 2, unten - 18, 0xFFD0D6DE);
        }
        // Knöpfe
        int by = z.y + z.h - 58;
        z.rund(z.x + 4, by - 6, z.b - 8, 50, 14f, 0x90000000);
        int w = (z.b - 8) / 5;
        boolean schirm = GruppenAnruf.bildschirm();
        boolean kamera = GruppenAnruf.eigeneKamera() && !schirm;
        int x0 = z.x + 4 + w / 2;
        AnrufSeite.kleinerKnopf(z, x0, by, GruppenAnruf.stumm() ? 0xFFFFFFFF : 0x50FFFFFF, GruppenAnruf.stumm() ? "Stumm an" : "Stumm",
                GruppenAnruf::stummUmschalten);
        AnrufSeite.kleinerKnopf(z, x0 + w, by, kamera ? 0x50FFFFFF : 0xFFFFFFFF, kamera ? "Kamera" : "Kamera aus",
                GruppenAnruf::kameraUmschalten);
        AnrufSeite.kleinerKnopf(z, x0 + 2 * w, by, 0x50FFFFFF, "Drehen", Anrufe::kameraDrehen);
        AnrufSeite.kleinerKnopf(z, x0 + 3 * w, by, schirm ? 0xFFFFFFFF : 0x50FFFFFF, schirm ? "Stopp" : "Teilen", () -> {
            if (GruppenAnruf.bildschirm()) {
                GruppenAnruf.bildschirmTeilen(false);
            } else {
                teilen.fragen(GruppenAnruf.bildschirmHindernis());
            }
        });
        AnrufSeite.kleinerKnopf(z, x0 + 4 * w, by, 0xFFFF3B30, "Auflegen", GruppenAnruf::verlassen);
        teilen.zeichnen(z, by - 6, null, () -> GruppenAnruf.bildschirmTeilen(true));
        String fehler = GruppenAnruf.tonFehler();
        if (fehler != null) {
            z.textMitte(z.gekuerzt(fehler, z.b - 12), z.x + z.b / 2, by - 18, 0xFFFF9F0A);
        }
    }

    private record Kachel(GruppenAnruf.Teilnehmer t, boolean ich) {
        String name() {
            return ich ? Relay.ich() : t.name();
        }
    }

    private void kachel(Zeichner z, Kachel k, int x, int y, int b, int h, boolean gross) {
        if (b < 8 || h < 8) {
            return;
        }
        String name = k.name() == null ? "Du" : k.name();
        float pegel = k.ich() ? GruppenAnruf.pegelIch() : GruppenAnruf.pegel(name);
        boolean stumm = k.ich() ? GruppenAnruf.stumm() : k.t().stumm();
        // Rahmen: grün beim Sprechen
        int rahmen = pegel > 0.06f && !stumm ? GRUEN : 0xFF2C2C2E;
        z.rund(x - 1, y - 1, b + 2, h + 2, 8f, rahmen);
        z.rund(x, y, b, h, 7f, 0xFF1C1C1E);
        boolean bild = false;
        boolean geteilt = false;
        if (k.ich()) {
            if (GruppenAnruf.bildschirm()) {
                AnrufSeite.geteilt(z, x, y, b, h, gross && h > 90);
                bild = true;
            } else if (GruppenAnruf.eigeneKamera()) {
                AnrufSeite.eigenesBild(z, x, y, b, h);
                bild = true;
            }
        } else if (k.t().kamera()) {
            var g = GruppenAnruf.gespraech();
            boolean quer = g != null && g.zeigtQuer(name);
            GruppenAnruf.Bild v = GruppenAnruf.bild(name, AnrufSeite.pixel(z, quer ? b : h));
            geteilt = v != null && v.b() > v.h();
            if (geteilt) {
                // In breiten Kacheln Platz für „Groß im Spiel zeigen“ und den Namen lassen
                int frei = b > 120 ? Math.min(AnrufSeite.GROSS_KNOPF + 14, Math.max(0, h - Math.round(b * 9 / 16f))) : 0;
                z.rechteck(x, y, b, h, 0xFF000000);
                AnrufSeite.schirm(z, v.textur(), v.b(), v.h(), x, y, b, h - frei);
                bild = true;
            } else if (v != null) {
                AnrufSeite.vollbild(z, v.textur(), v.b(), v.h(), x, y, b, h);
                bild = true;
            }
        }
        if (!bild) {
            int g = Math.max(16, Math.min(Math.min(b, h) / 2, 56));
            Freund f = freund(name);
            UUID u = k.ich() ? null : k.t().uuid();
            Bitmoji.kopf(z, f != null ? f.uuid() : u, f == null ? (k.ich() ? Relay.ichSkin() : null) : f.skin(), x + (b - g) / 2,
                    y + (h - g) / 2 - 4, g, pegel > 0.06f && !stumm ? GRUEN : 0xFF3A3A3C);
        }
        // Name unten links (+ Stumm-Symbol)
        String text = k.ich() ? "Du" : name;
        float sk = gross ? 0.8f : 0.6f;
        int tb = Math.round(z.font.width(text) * sk) + (stumm ? 12 : 0) + 8;
        tb = Math.min(tb, b - 4);
        int ty = y + h - (gross ? 13 : 10);
        z.rund(x + 2, ty - 1, tb, gross ? 11 : 9, 4f, 0x90000000);
        de.ja45.handy.erweiterung.ui.Bausteine.textSkaliert(z, z.gekuerzt(text, Math.round((b - 20) / sk)), x + 6, ty + 1, sk, Farben.WEISS);
        if (stumm) {
            de.ja45.handy.erweiterung.musik.Symbole.mikrofon(z, x + 2 + tb - 7, ty + (gross ? 4 : 3), gross ? 8 : 6, 0xFFFF453A, true);
        }
        final String n = k.ich() ? Relay.ich() : name;
        z.klickbar(x, y, b, h, () -> fokus = n != null && n.equalsIgnoreCase(fokus) ? null : n);
        if (geteilt && b > 120) {
            AnrufSeite.grossKnopf(z, x + b / 2, y + h - AnrufSeite.GROSS_KNOPF - 8);
        }
    }

    private static Freund freund(String name) {
        Freund f = Relay.freund(name);
        if (f != null) {
            return f;
        }
        Relay.Gruppe g = Relay.gruppe(GruppenAnruf.gruppe());
        if (g != null) {
            for (Freund m : g.mitglieder()) {
                if (m.name().equalsIgnoreCase(name)) {
                    return m;
                }
            }
        }
        return null;
    }

    private static void hintergrund(Zeichner z) {
        for (int i = 0; i < z.h; i += 4) {
            float t = i / (float) z.h;
            int r = Math.round(0x22 * (1 - t) + 0x0B * t);
            int g = Math.round(0x1F * (1 - t) + 0x0F * t);
            int b = Math.round(0x3A * (1 - t) + 0x14 * t);
            z.rechteck(z.x, z.y + i, z.b, Math.min(4, z.h - i), 0xFF000000 | r << 16 | g << 8 | b);
        }
    }

    private void klingeln(Zeichner z) {
        Relay.Gruppe g = Relay.gruppe(GruppenAnruf.gruppe());
        int mitte = z.x + z.b / 2;
        int gr = 56;
        int ky = z.y + 50;
        float puls = (float) (Math.sin(System.currentTimeMillis() / 180.0) * 0.5 + 0.5);
        z.kreis(mitte, ky + gr / 2f, gr / 2f + 4 + puls * 8, 0x30FFFFFF);
        if (g != null) {
            ChatSeite.gruppenBild(z, g, mitte - gr / 2, ky, gr);
        } else {
            z.kreis(mitte, ky + gr / 2f, gr / 2f, 0xFF5E5CE6);
        }
        int ty = ky + gr + 14;
        z.textKleinMitte(GruppenAnruf.gruppenName() == null ? "Gruppe" : GruppenAnruf.gruppenName(), mitte, ty, 1.5f, Farben.WEISS);
        z.textMitte(z.gekuerzt((GruppenAnruf.von() == null ? "Jemand" : GruppenAnruf.von())
                + (GruppenAnruf.video() ? " – Gruppen-Videoanruf" : " – Gruppenanruf"), z.b - 10), mitte, ty + 18, 0xFFB0B8C4);
        GruppenAnruf.Laufend l = GruppenAnruf.laufend(GruppenAnruf.gruppe());
        if (l != null && !l.teilnehmer().isEmpty()) {
            List<String> namen = new ArrayList<>();
            for (GruppenAnruf.Teilnehmer t : l.teilnehmer()) {
                namen.add(t.name());
            }
            z.textMitte(z.gekuerzt("Dabei: " + String.join(", ", namen), z.b - 14), mitte, ty + 32, 0xFF8E8E93);
        }
        int by = z.y + z.h - 56;
        AnrufSeite.knopf(z, z.x + z.b / 4, by, 0xFFFF3B30, "Ablehnen", GruppenAnruf::ablehnen);
        AnrufSeite.knopf(z, z.x + 3 * z.b / 4, by, 0xFF30D158, "Annehmen", GruppenAnruf::annehmen);
    }

    private void vorbei(Zeichner z) {
        if (endeGesehen == 0) {
            endeGesehen = System.currentTimeMillis();
        }
        z.textKleinMitte(GruppenAnruf.gruppenName() == null ? "Gruppenanruf" : GruppenAnruf.gruppenName(), z.x + z.b / 2,
                z.y + z.h / 2 - 20, 1.4f, Farben.WEISS);
        z.textMitte(GruppenAnruf.meldung() == null ? "Anruf beendet" : GruppenAnruf.meldung(), z.x + z.b / 2, z.y + z.h / 2, 0xFFB0B8C4);
        if (System.currentTimeMillis() - endeGesehen > 1500) {
            endeGesehen = Long.MAX_VALUE;
            HandyIntegration.zurueck();
        }
    }
}
