package de.ja45.handy.erweiterung.familylink.ui;

import de.ja45.handy.erweiterung.familylink.Einladung;
import de.ja45.handy.erweiterung.familylink.FamilyLink;
import de.ja45.handy.erweiterung.familylink.FamilyLinkDienst;
import de.ja45.handy.erweiterung.familylink.Verbindung;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.permissions.Sperrmaske;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;

/** Hauptseite der Family-Link-App: Einladen, Beitreten, eigene Einschränkungen, verbundene Personen. */
public final class FamilyLinkSeite implements Seite {
    private final Rollbereich rolle = new Rollbereich();
    private final long geoeffnet = System.currentTimeMillis();
    private String meldung;
    private int meldungFarbe;
    private long meldungBis;
    private long kopiertBis;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        FamilyLinkDienst d = FamilyLink.dienst();
        int oben = Bausteine.seite(z, "Family Link");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        float ein = Bausteine.einblenden(geoeffnet, 250);
        int y = rolle.beginnen(z, oben) + Math.round((1f - ein) * 10);

        if (!FamilyLink.installiert()) {
            y = Bausteine.absatz(z, "Family Link ist nicht installiert. Öffne den AppStore, um die App zu laden.",
                    x + 4, y + 6, b - 8, Farben.TEXT_GRAU);
            rolle.beenden(z, y);
            return;
        }

        y = einladenKarte(z, d, x, y, b);
        y = eigeneEinschraenkungen(z, d, x, y, b);
        y = personen(z, d, x, y, b);

        if (meldung != null && System.currentTimeMillis() < meldungBis) {
            y = Bausteine.absatz(z, meldung, x + 4, y, b - 8, meldungFarbe) + 4;
        }

        // Fußzeile
        int fy = y + 2;
        Bausteine.karte(z, x, fy, b, 20);
        z.text(z.gekuerzt(b >= 130 ? "Einstellungen & Hilfe" : "Einstellungen", b - 24), x + 8, fy + 6, Farben.TEXT);
        Bausteine.pfeil(z, x + b - 8, fy + 6);
        rolle.klickbar(z, x, fy, b, 20, () -> HandyIntegration.oeffnen(new FamilyLinkEinstellungenSeite()));
        y = fy + 26;
        rolle.beenden(z, y);
    }

    private int einladenKarte(Zeichner z, FamilyLinkDienst d, int x, int y, int b) {
        long jetzt = System.currentTimeMillis();
        Optional<Einladung> e = d.aktuelleEinladung();
        Optional<String> laufend = d.laufenderBeitritt();
        boolean nebeneinander = (b - 20) / 2 >= Math.max(z.font.width("Neuer Code"), z.font.width("Kopiert ✓")) + 8;
        if (e.isPresent()) {
            Einladung inv = e.get();
            int h = 52 + (nebeneinander ? 18 : 36);
            Bausteine.karte(z, x, y, b, h);
            z.text(Bausteine.passend(z, b - 16, "Dein Einladungscode", "Dein Code", "Code"), x + 8, y + 6, Farben.TEXT_GRAU);
            float puls = 0.85f + 0.15f * (float) Math.sin(jetzt / 300.0);
            int codeFarbe = Bausteine.mischen(Farben.TEXT, Bausteine.GELB, puls);
            Bausteine.textPassend(z, inv.code(), x + 8, y + 17, b - 16, 1.5f, 0.6f, codeFarbe);
            long rest = inv.restSekunden(jetzt);
            float anteil = rest / (FamilyLinkDienst.EINLADUNG_GUELTIG_MS / 1000f);
            Bausteine.fortschritt(z, x + 8, y + 32, b - 16, 3, anteil, rest < 60 ? Bausteine.ORANGE : Farben.GRUEN);
            String zeit = String.format("noch %d:%02d", rest / 60, rest % 60);
            z.text(z.gekuerzt(b >= 130 ? zeit + " · einmal gültig" : zeit, b - 16), x + 8, y + 39, Farben.TEXT_GRAU);
            String kopierText = jetzt < kopiertBis ? "Kopiert ✓" : "Kopieren";
            Runnable kopieren = () -> {
                Minecraft.getInstance().keyboardHandler.setClipboard(inv.code());
                kopiertBis = System.currentTimeMillis() + 1500;
            };
            int ky = y + 52;
            if (nebeneinander) {
                int kb = (b - 20) / 2;
                knopf(z, x + 8, ky, kb, kopierText, Farben.FLAECHE_HELL, Farben.BLAU, kopieren);
                knopf(z, x + 12 + kb, ky, kb, "Neuer Code", Farben.FLAECHE_HELL, Farben.TEXT, this::codeErstellen);
            } else {
                knopf(z, x + 8, ky, b - 16, kopierText, Farben.FLAECHE_HELL, Farben.BLAU, kopieren);
                knopf(z, x + 8, ky + 18, b - 16, "Neuer Code", Farben.FLAECHE_HELL, Farben.TEXT, this::codeErstellen);
            }
            y += h + 4;
        } else {
            int h = 46;
            Bausteine.karte(z, x, y, b, h);
            z.text(Bausteine.passend(z, b - 16, "Jemanden verbinden", "Verbinden"), x + 8, y + 6, Farben.TEXT);
            z.text(Bausteine.passend(z, b - 16, "Code erstellen und teilen", "Code teilen"), x + 8, y + 16, Farben.TEXT_GRAU);
            knopf(z, x + 8, y + 27, b - 16, "Code erstellen", Farben.BLAU, Farben.WEISS, this::codeErstellen);
            y += h + 4;
        }

        Bausteine.karte(z, x, y, b, 20);
        z.text(Bausteine.passend(z, b - 24, "Code eingeben", "Beitreten"), x + 8, y + 6, Farben.BLAU);
        Bausteine.pfeil(z, x + b - 6, y + 6);
        rolle.klickbar(z, x, y, b, 20, () -> HandyIntegration.oeffnen(new BeitretenSeite()));
        y += 24;

        if (laufend.isPresent()) {
            Bausteine.karte(z, x, y, b, 18);
            Bausteine.laden(z, x + 10, y + 9, Farben.BLAU);
            z.text(z.gekuerzt("Warte auf " + laufend.get() + " …", b - 30), x + 20, y + 5, Farben.TEXT_GRAU);
            y += 22;
        }
        return y + 4;
    }

    /** Knopf in Kartenbreite (rund, Text mittig, gekürzt). */
    private void knopf(Zeichner z, int x, int y, int b, String text, int hintergrund, int textFarbe, Runnable aktion) {
        boolean ueber = rolle.ueber(z, x, y, b, 14);
        z.rund(x, y, b, 14, 7f, ueber ? de.ja45.handy.mod.ui.Zeichner.heller(hintergrund) : hintergrund);
        String t = switch (text) {
            case "Kopieren" -> Bausteine.passend(z, b - 6, "Kopieren", "Kopie");
            case "Neuer Code" -> Bausteine.passend(z, b - 6, "Neuer Code", "Neu");
            case "Code erstellen" -> Bausteine.passend(z, b - 6, "Code erstellen", "Erstellen", "Neu");
            default -> z.gekuerzt(text, b - 6);
        };
        z.textMitte(t, x + b / 2, y + 3, textFarbe);
        rolle.klickbar(z, x, y, b, 14, aktion);
    }

    private void codeErstellen() {
        try {
            Einladung e = FamilyLink.dienst().einladungErstellen();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                // Gleiche Ausgabe wie /fam: nur der Code.
                mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal(e.code())
                        .withStyle(net.minecraft.ChatFormatting.GOLD, net.minecraft.ChatFormatting.BOLD), false);
            }
        } catch (IllegalStateException ex) {
            melden(ex.getMessage(), Farben.ROT);
        }
    }

    private int eigeneEinschraenkungen(Zeichner z, FamilyLinkDienst d, int x, int y, int b) {
        List<Verbindung> verwalter = new ArrayList<>();
        for (Verbindung v : d.verwalter()) {
            if (!v.beendet) {
                verwalter.add(v);
            }
        }
        if (verwalter.isEmpty()) {
            return y;
        }
        y = Bausteine.abschnitt(z, "Für dich", y);
        int maske = d.wirksameSperren();
        boolean allePausiert = verwalter.stream().allMatch(v -> v.pausiert);
        int h = 52;
        Bausteine.karte(z, x, y, b, h);
        int farbe = maske == 0 ? Farben.GRUEN : Bausteine.ORANGE;
        Bausteine.symbolKreis(z, x + 6, y + 6, 14, farbe, maske == 0 ? "✓" : "!");
        String titel = maske == 0 ? (allePausiert ? "Pausiert" : "Nichts gesperrt")
                : Sperrmaske.anzahlGesperrt(maske) + " gesperrt";
        z.text(z.gekuerzt(titel, b - 32), x + 26, y + 9, Farben.TEXT);
        z.text(z.gekuerzt(maske == 0 ? "Du kannst alles tun" : Sperrmaske.beschreiben(maske), b - 14), x + 7, y + 24,
                Farben.TEXT_GRAU);
        Bausteine.linie(z, x + 6, y + 35, b - 12);
        z.text(z.gekuerzt("Pausieren", b - 40), x + 7, y + 40, Farben.TEXT);
        Bausteine.schalter(z, "fl:allepause", x + b - 28, y + 38, allePausiert, true, null);
        rolle.klickbar(z, x, y + 35, b, 17, () -> d.allePausieren(!allePausiert));
        return y + h + 8;
    }

    private int personen(Zeichner z, FamilyLinkDienst d, int x, int y, int b) {
        List<Verbindung> alle = d.verbindungen();
        y = Bausteine.abschnitt(z, b >= 130 ? "Verbundene Personen" : "Personen", y);
        if (alle.isEmpty()) {
            int hh = Bausteine.absatzHoehe(z, "Noch niemand verbunden. Erstelle oben einen Code.", b - 16) + 12;
            Bausteine.karte(z, x, y, b, hh);
            Bausteine.absatz(z, "Noch niemand verbunden. Erstelle oben einen Code.", x + 8, y + 6, b - 16, Farben.TEXT_GRAU);
            return y + hh + 8;
        }
        int h = 30;
        // Ausgewählte Person zuerst, danach Mitglieder, dann Verwalter, beendete am Ende.
        List<Verbindung> sortiert = new ArrayList<>(alle);
        String gewaehlt = d.daten().ausgewaehlt;
        sortiert.sort((a, c) -> Integer.compare(rang(a, gewaehlt), rang(c, gewaehlt)));
        Bausteine.karte(z, x, y, b, h * sortiert.size());
        for (int i = 0; i < sortiert.size(); i++) {
            Verbindung v = sortiert.get(i);
            int zy = y + i * h;
            if (i > 0) {
                Bausteine.linie(z, x + 30, zy, b - 30);
            }
            if (rolle.ueber(z, x, zy, b, h)) {
                z.rund(x, zy, b, h, 7f, Farben.FLAECHE_HELL);
            }
            boolean online = d.istOnline(v.name);
            Bausteine.gesicht(z, FamilyLink.uuidVon(v), v.name, x + 6, zy + 6, 18);
            if (!v.beendet) {
                Bausteine.statusPunkt(z, x + 23, zy + 23, online);
            }
            boolean istGewaehlt = v.name.equalsIgnoreCase(gewaehlt);
            int nameFarbe = v.beendet ? Farben.TEXT_GRAU : Farben.TEXT;
            int textB = b - 30 - (istGewaehlt ? 20 : 12);
            z.text(z.gekuerzt(v.name, textB), x + 30, zy + 6, nameFarbe);
            z.text(z.gekuerzt(untertitel(v, online), textB), x + 30, zy + 17, statusFarbe(v));
            if (istGewaehlt) {
                z.kreis(x + b - 18, zy + h / 2f, 2f, Farben.BLAU);
            }
            Bausteine.pfeil(z, x + b - 6, zy + 11);
            final String name = v.name;
            final var r = v.rolle;
            rolle.klickbar(z, x, zy, b, h, () -> HandyIntegration.oeffnen(new PersonSeite(name, r)));
        }
        return y + h * sortiert.size() + 8;
    }

    private static int rang(Verbindung v, String gewaehlt) {
        if (v.beendet) {
            return 4;
        }
        if (v.name.equalsIgnoreCase(gewaehlt)) {
            return 0;
        }
        return v.istVerwalter() ? 1 : 2;
    }

    static String untertitel(Verbindung v, boolean online) {
        if (v.beendet) {
            return v.beendetGrund != null ? v.beendetGrund : "Beendet";
        }
        if (v.istVerwalter()) {
            if (v.pausiert) {
                return "hat pausiert";
            }
            if (!v.synchronisiert()) {
                return online ? "wird abgeglichen" : "wartet (offline)";
            }
            int n = Sperrmaske.anzahlGesperrt(v.gesperrt);
            return n == 0 ? "alles erlaubt" : n + " gesperrt";
        }
        return v.pausiert ? "verwaltet dich · Pause" : "verwaltet dich";
    }

    static int statusFarbe(Verbindung v) {
        if (v.beendet) {
            return Farben.mitAlpha(Farben.TEXT_GRAU, 0xA0);
        }
        if (v.pausiert) {
            return Bausteine.ORANGE;
        }
        return Farben.TEXT_GRAU;
    }

    private void melden(String text, int farbe) {
        meldung = text;
        meldungFarbe = farbe;
        meldungBis = System.currentTimeMillis() + 5000;
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
