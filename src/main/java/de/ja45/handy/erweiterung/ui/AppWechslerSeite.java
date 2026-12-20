package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Hintergruende;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderPipelines;
import org.lwjgl.glfw.GLFW;

/**
 * App-Übersicht wie beim echten Handy: die zuletzt benutzten Apps als Karten mit Live-Vorschau nebeneinander.
 * Karte antippen = App genau so weiter benutzen; nach oben ziehen oder ✕ = App schließen; Mausrad oder
 * seitlich ziehen = blättern; daneben tippen = Startbildschirm.
 */
public final class AppWechslerSeite implements Seite {
    private float pos;
    private int auswahl;
    // Ziehen
    private boolean warUnten;
    private boolean zugAktiv;
    private int startX;
    private int startY;
    private float zugX;
    private float zugY;
    private boolean gezogen;
    private AppWechsel.Eintrag gezogenerEintrag;
    /** Tippen wirkt erst beim Loslassen (sonst würde jedes Ziehen schon eine App öffnen). */
    private Runnable wartend;

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Hintergruende.zeichnen(z, HandyMod.einstellungen().hintergrundStart, z.x, z.y, z.b, z.h);
        z.rechteck(z.x, z.y, z.b, z.h, 0xB0000000);
        List<AppWechsel.Eintrag> liste = new ArrayList<>(AppWechsel.liste());
        // daneben tippen → Startbildschirm (zuerst angemeldet = ganz unten, Karten liegen darüber)
        z.klickbar(z.x, z.y + 14, z.b, z.h - 14, () -> wartend = anzeige::home);
        if (liste.isEmpty()) {
            z.textMitte("Keine geöffneten Apps", z.x + z.b / 2, z.y + z.h / 2 - 10, Farben.WEISS);
            z.textMitte("Antippen für den Startbildschirm", z.x + z.b / 2, z.y + z.h / 2 + 4, 0x90FFFFFF);
            return;
        }
        auswahl = Math.max(0, Math.min(liste.size() - 1, auswahl));
        ziehen(z, liste);
        pos += (auswahl - pos) * 0.3f;
        if (Math.abs(auswahl - pos) < 0.002f) {
            pos = auswahl;
        }
        int kb = Math.round(z.b * 0.66f);
        int kh = Math.round(kb * z.h / (float) z.b);
        int abstand = kb + 14;
        int ky = z.y + (z.h - kh) / 2 - 4;
        float anzeigePos = pos - zugX / abstand;
        boolean ruhig = Math.abs(anzeigePos - auswahl) < 0.02f && !gezogen;
        for (int i = 0; i < liste.size(); i++) {
            AppWechsel.Eintrag e = liste.get(i);
            int kx = Math.round(z.x + (z.b - kb) / 2f + (i - anzeigePos) * abstand);
            if (kx + kb < z.x - 4 || kx > z.x + z.b + 4) {
                continue;
            }
            int hoch = e == gezogenerEintrag && zugY < 0 ? Math.round(zugY) : 0;
            karte(z, e, kx, ky + hoch, kb, kh);
            if (ruhig) {
                final int idx = i;
                z.klickbar(kx, ky, kb, kh, () -> wartend = () -> {
                    if (idx == auswahl) {
                        AppWechsel.wiederherstellen(anzeige, e);
                    } else {
                        auswahl = idx;
                    }
                });
                // Schließen
                int sx = kx + kb / 2;
                int sy = ky + kh + 10;
                z.kreis(sx, sy, 7f, 0x80FFFFFF);
                z.textMitte("✕", sx, sy - 4, 0xFF1C1C1E);
                z.klickbar(sx - 9, sy - 9, 18, 18, () -> AppWechsel.schliessen(e));
            }
        }
        if (liste.size() > 1) {
            String alle = "Alle schließen";
            int ab = z.font.width(alle) + 12;
            z.rund(z.x + (z.b - ab) / 2f, z.y + 20, ab, 13, 6.5f, 0x60FFFFFF);
            z.textMitte(alle, z.x + z.b / 2, z.y + 23, Farben.WEISS);
            z.klickbar(z.x + (z.b - ab) / 2, z.y + 18, ab, 17, AppWechsel::alleSchliessen);
        }
    }

    /** Eine Karte: Symbol und Name darüber, darunter die verkleinerte, laufende Seite der App. */
    private static void karte(Zeichner z, AppWechsel.Eintrag e, int kx, int ky, int kb, int kh) {
        if (e.symbol != null) {
            z.g.blit(RenderPipelines.GUI_TEXTURED, HandyMod.id("textures/gui/" + e.symbol + ".png"), kx, ky - 15, 0, 0, 12, 12, 64, 64, 64, 64);
        }
        z.text(z.gekuerzt(e.name, kb - 16), kx + (e.symbol != null ? 15 : 0), ky - 13, Farben.WEISS);
        z.rund(kx - 1, ky - 1, kb + 2, kh + 2, 8f, 0x60FFFFFF);
        z.rund(kx, ky, kb, kh, 7f, 0xFF000000);
        // Vorschau: die oberste Seite der App, verkleinert und ohne Tippflächen
        z.g.nextStratum();
        z.schere(kx, ky, kx + kb, ky + kh);
        float s = kb / (float) z.b;
        z.g.pose().pushMatrix();
        try {
            z.g.pose().translate(kx, ky);
            z.g.pose().scale(s, s);
            z.g.pose().translate(-z.x, -z.y);
            Zeichner vorschau = new Zeichner(z.g, z.x, z.y, z.b, z.h, -1, -1, z.faktor * s, new ArrayList<>());
            e.oben().zeichnen(vorschau, HandyMod.anzeige());
        } catch (Throwable t) {
            HandyErweiterung.LOG.debug("[HandyErweiterung] Vorschau in der App-Übersicht", t);
        } finally {
            z.g.pose().popMatrix();
            z.schereAus();
        }
        z.g.nextStratum();
    }

    /** Seitlich ziehen = blättern, nach oben ziehen = App schließen. */
    private void ziehen(Zeichner z, List<AppWechsel.Eintrag> liste) {
        boolean unten;
        try {
            long f = net.minecraft.client.Minecraft.getInstance().getWindow().handle();
            unten = GLFW.glfwGetMouseButton(f, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        } catch (RuntimeException ex) {
            unten = false;
        }
        boolean gueltig = z.mausX >= 0 && z.mausY >= 0;
        if (unten && !warUnten) {
            zugAktiv = gueltig;
            startX = z.mausX;
            startY = z.mausY;
            gezogen = false;
            gezogenerEintrag = auswahl < liste.size() ? liste.get(auswahl) : null;
        }
        if (unten && zugAktiv && gueltig) {
            int dx = z.mausX - startX;
            int dy = z.mausY - startY;
            if (!gezogen && (Math.abs(dx) > 8 || Math.abs(dy) > 8)) {
                gezogen = true;
            }
            if (gezogen) {
                if (Math.abs(dy) > Math.abs(dx) && dy < 0) {
                    zugY = dy;
                    zugX = 0;
                } else {
                    zugX = dx;
                    zugY = 0;
                }
            }
        }
        if (!unten && warUnten && gezogen) {
            int abstand = Math.round(z.b * 0.66f) + 14;
            if (zugY < -40 && gezogenerEintrag != null) {
                AppWechsel.schliessen(gezogenerEintrag);
            } else if (zugX < -abstand / 4f) {
                pos -= zugX / abstand;
                auswahl = Math.min(liste.size() - 1, auswahl + 1);
            } else if (zugX > abstand / 4f) {
                pos -= zugX / abstand;
                auswahl = Math.max(0, auswahl - 1);
            }
        }
        if (wartend != null && !unten) {
            Runnable a = wartend;
            wartend = null;
            if (!gezogen) {
                a.run();
            }
        }
        if (!unten) {
            zugX = 0;
            zugY = 0;
            zugAktiv = false;
            if (!warUnten) {
                gezogen = false;
            }
        }
        warUnten = unten;
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        int n = AppWechsel.liste().size();
        auswahl = Math.max(0, Math.min(n - 1, auswahl + (delta < 0 ? 1 : -1)));
        return true;
    }

    /** Für Tests. */
    public int auswahl() {
        return auswahl;
    }
}
