package de.ja45.handy.erweiterung.mitteilungen;

import de.ja45.handy.erweiterung.messenger.Anrufe;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Pop-up-Mitteilungen oben rechts im Spiel, solange das Handy zu ist – wie Banner auf dem iPhone, nur am
 * Bildschirmrand. Ist das Handy offen, erscheint stattdessen das Banner im Handy.
 */
public final class HudPopups {
    public static final long DAUER_MS = 5500;
    private static final int MAX = 3;
    private static final int BREITE = 170;
    private static final int HOEHE = 38;
    private static final List<Mitteilungen.Mitteilung> AKTIV = new ArrayList<>();

    private HudPopups() {
    }

    public static void registrieren() {
        HudElementRegistry.addLast(HandyMod.id("popup_mitteilungen"), (g, zeit) -> zeichnen(g));
    }

    /** Neue Mitteilung: als Pop-up zeigen, wenn das Handy zu ist. */
    static synchronized void neu(Mitteilungen.Mitteilung m) {
        if (handyOffen() || Mitteilungen.nichtStoeren()) {
            return;
        }
        AKTIV.add(0, m);
        while (AKTIV.size() > MAX) {
            AKTIV.remove(AKTIV.size() - 1);
        }
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.6f, 0.45f)));
    }

    static synchronized void entfernen(Mitteilungen.Mitteilung m) {
        AKTIV.remove(m);
    }

    public static synchronized int anzahl() {
        return AKTIV.size();
    }

    /** Zeigt das Handy Mitteilungen selbst an? Quer im Vollbild nicht, da soll nichts über dem Video liegen. */
    private static boolean handyOffen() {
        return HandyMod.anzeige() != null && HandyMod.anzeige().offen() && !de.ja45.handy.erweiterung.webapp.QuerHandy.aktiv();
    }

    static synchronized void zeichnen(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        long jetzt = System.currentTimeMillis();
        if (handyOffen()) {
            AKTIV.clear(); // im Handy gibt es das Banner und die Mitteilungszentrale
            return;
        }
        AKTIV.removeIf(m -> jetzt - m.zeit() > DAUER_MS || Mitteilungen.nichtStoeren());
        boolean gruppe = de.ja45.handy.erweiterung.messenger.GruppenAnruf.zustand()
                == de.ja45.handy.erweiterung.messenger.GruppenAnruf.Zustand.KLINGELT;
        boolean anruf = Anrufe.zustand() == Anrufe.Zustand.KLINGELT || gruppe;
        if (AKTIV.isEmpty() && !anruf) {
            return;
        }
        int rechts = g.guiWidth() - 4;
        int y = 4 + effektHoehe(mc);
        Zeichner z = new Zeichner(g, 0, 0, g.guiWidth(), g.guiHeight(), -1, -1);
        String taste = HandyMod.taste() == null ? "" : HandyMod.taste().getTranslatedKeyMessage().getString();
        if (anruf) {
            // Eingehender Anruf bleibt stehen, bis angenommen/abgelehnt wird
            String titel = gruppe ? de.ja45.handy.erweiterung.messenger.GruppenAnruf.gruppenName() + " – "
                    + (de.ja45.handy.erweiterung.messenger.GruppenAnruf.video() ? "Gruppen-Video" : "Gruppenanruf")
                    : Anrufe.mit() + (Anrufe.video() ? " – FaceTime-Video" : " ruft an");
            karte(z, rechts - BREITE, y, "app_messenger", "MESSENGER", titel,
                    taste.isEmpty() ? "Handy öffnen zum Annehmen" : "Handy öffnen [" + taste + "] zum Annehmen", 1f, true);
            y += HOEHE + 4;
        }
        boolean erste = true;
        for (Mitteilungen.Mitteilung m : AKTIV) {
            long alter = jetzt - m.zeit();
            float rein = Math.min(1f, alter / 220f);
            float raus = Math.min(1f, (DAUER_MS - alter) / 300f);
            float t = Math.max(0f, Math.min(rein, raus));
            t = 1 - (1 - t) * (1 - t);
            int x = Math.round(rechts - BREITE + (1 - t) * (BREITE + 8));
            karte(z, x, y, m.symbol(), m.app().toUpperCase(Locale.GERMAN), m.titel(), m.text(), t, false);
            if (erste && !taste.isEmpty() && t > 0.5f) {
                // Hinweis, wie man das Handy öffnet – in der Kopfzeile links neben „jetzt“
                String hinweis = "[" + taste + "] öffnen";
                int hb = Math.round(z.font.width(hinweis) * 0.6f);
                z.textKleinMitte(hinweis, x + BREITE - 6 - z.font.width("jetzt") - 6 - hb / 2, y + 6, 0.6f, 0x80FFFFFF);
            }
            erste = false;
            y += Math.round((HOEHE + 4) * t);
        }
    }

    private static void karte(Zeichner z, int x, int y, String symbol, String app, String titel, String text, float deckung, boolean puls) {
        int a = Math.round(0xE8 * Math.max(0.2f, deckung));
        z.rund(x, y + 1, BREITE, HOEHE, 9f, (Math.round(0x50 * deckung) << 24));
        z.rund(x, y, BREITE, HOEHE, 9f, (a << 24) | 0x202024);
        if (puls) {
            float p = (float) (Math.sin(System.currentTimeMillis() / 180.0) * 0.5 + 0.5);
            z.rund(x, y, 3, HOEHE, 1.5f, (Math.round(0x80 + 0x7F * p) << 24) | 0x30D158);
        }
        Bausteine.icon(z, symbol == null ? "app_messenger" : symbol, x + 6, y + 6, 16);
        z.text(z.gekuerzt(app, BREITE - 100), x + 27, y + 5, 0xB0FFFFFF);
        z.textRechts("jetzt", x + BREITE - 6, y + 5, 0x90FFFFFF);
        z.text(z.gekuerzt(titel == null ? "" : titel, BREITE - 33), x + 27, y + 15, 0xFFFFFFFF);
        z.text(z.gekuerzt(text == null ? "" : text, BREITE - 33), x + 27, y + 25, 0xD0FFFFFF);
    }

    /** Platz für die Trank-Effekt-Symbole oben rechts lassen. */
    private static int effektHoehe(Minecraft mc) {
        if (mc.player == null || mc.player.getActiveEffects().isEmpty()) {
            return 0;
        }
        boolean gut = false;
        boolean schlecht = false;
        for (var e : mc.player.getActiveEffects()) {
            if (!e.showIcon()) {
                continue;
            }
            if (e.getEffect().value().isBeneficial()) {
                gut = true;
            } else {
                schlecht = true;
            }
        }
        return (gut ? 26 : 0) + (schlecht ? 26 : 0);
    }
}
