package de.ja45.handy.erweiterung.webapp;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.mod.HandyMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.glfw.GLFWNativeX11;

/** Was Discords Seite über discord.js vom Handy will: Rechte, Mitteilungen, Dateien, kleines Fenster. */
final class ChatNachrichten {
    private ChatNachrichten() {
    }

    /** Kommt von einem Thread des Browsers. */
    static void annehmen(WebApp app, WebAppTab seite, String art, JsonObject o) {
        Minecraft mc = Minecraft.getInstance();
        switch (art) {
            case "frage" -> mc.execute(() -> recht(app, seite, zahl(o, "frage"), text(o, "was")));
            case "mitteilung" -> mc.execute(() -> mitteilung(app, seite, zahl(o, "mitteilung"), text(o, "titel"), text(o, "text")));
            case "laden" -> WebAppDateien.laden(app, text(o, "url"));
            case "klein" -> mc.execute(() -> {
                if (WebApp.zeigt(HandyMod.anzeige(), app)) {
                    HandyMod.anzeige().schliessen(); // läuft gerade ein Stream, übernimmt ihn das kleine Fenster
                }
            });
            case "esc" -> seite.taste("Escape", "Escape", 27, 0);
            default -> {
                // unbekannt
            }
        }
    }

    private static void mitteilung(WebApp app, WebAppTab seite, int nummer, String titel, String text) {
        if (!WebAppDaten.get().mitteilungen || titel.isEmpty() || WebApp.zeigt(HandyMod.anzeige(), app)) {
            return;
        }
        Mitteilungen.hinzufuegen(app.name, app.symbol, titel, text, () -> {
            if (!WebApp.zeigt(HandyMod.anzeige(), app)) {
                HandyIntegration.oeffnen(app.neueSeite());
            }
            if (app.seite() == seite) {
                seite.mitteilung(nummer);
            }
        });
    }

    // ------------------------------------------------------------------ Mikrofon, Kamera, Bildschirm

    private static void recht(WebApp app, WebAppTab seite, int nr, String was) {
        if (app.seite() != seite) {
            return;
        }
        if (!Browser.aufnahme()) {
            app.frage(new WebAppFrage("Einmal neu starten", "Mikrofon, Kamera und Übertragen gehen, sobald du Minecraft einmal neu gestartet hast. "
                    + "Zuhören und Zuschauen geht schon jetzt.", List.of(new WebAppFrage.Knopf("OK", true, () -> seite.antwort(nr, false))),
                    () -> seite.antwort(nr, false)));
            return;
        }
        WebAppDaten d = WebAppDaten.get();
        switch (was) {
            case "mikrofon" -> {
                if (d.mikrofon != null) {
                    seite.antwort(nr, d.mikrofon);
                } else {
                    fragen(app, seite, nr, "Mikrofon", "Damit dich andere im Sprachkanal hören. Ändern: unten auf die drei Punkte.", an -> d.mikrofon = an);
                }
            }
            case "kamera", "beides" -> {
                boolean beides = was.equals("beides");
                if (Boolean.TRUE.equals(d.kamera) && (!beides || Boolean.TRUE.equals(d.mikrofon))) {
                    seite.antwort(nr, true);
                } else { // Kamera: nach einem Nein beim nächsten Mal wieder fragen, man hat sie ja gerade selbst eingeschaltet
                    fragen(app, seite, nr, beides ? "Kamera und Mikrofon" : "Kamera", "Andere sehen das Bild deiner Webcam.", an -> {
                        d.kamera = an;
                        if (beides && an) {
                            d.mikrofon = true;
                        }
                    });
                }
            }
            case "bildschirm" -> bildschirm(app, seite, nr);
            default -> seite.antwort(nr, false);
        }
    }

    private static void fragen(WebApp app, WebAppTab seite, int nr, String was, String wozu, java.util.function.Consumer<Boolean> merken) {
        app.frage(new WebAppFrage(was + " erlauben?", wozu, List.of(
                new WebAppFrage.Knopf("Nein", false, () -> {
                    merken.accept(false);
                    WebAppDaten.speichern();
                    seite.antwort(nr, false);
                }),
                new WebAppFrage.Knopf("Erlauben", true, () -> {
                    merken.accept(true);
                    WebAppDaten.speichern();
                    seite.antwort(nr, true);
                })), () -> seite.antwort(nr, false)));
    }

    private static void bildschirm(WebApp app, WebAppTab seite, int nr) {
        String fenster = fensterKennung();
        List<WebAppFrage.Knopf> k = new ArrayList<>();
        if (fenster != null) {
            k.add(new WebAppFrage.Knopf("Nur Minecraft", true, () -> seite.antwort(nr, fenster)));
        }
        k.add(new WebAppFrage.Knopf("Ganzer Bildschirm", fenster == null, () -> seite.antwort(nr, true)));
        k.add(new WebAppFrage.Knopf("Abbrechen", false, () -> seite.antwort(nr, false)));
        app.frage(new WebAppFrage("Was willst du übertragen?", "„Ganzer Bildschirm“ zeigt alles, auch andere Fenster. Der Ton vom Spiel wird nicht übertragen.", k,
                () -> seite.antwort(nr, false)));
    }

    /** Das Minecraft-Fenster so, wie Chromium Fenster nennt, oder null (z. B. unter Wayland). */
    static String fensterKennung() {
        try {
            long f = Minecraft.getInstance().getWindow().handle();
            long id = switch (GLFW.glfwGetPlatform()) {
                case GLFW.GLFW_PLATFORM_WIN32 -> GLFWNativeWin32.glfwGetWin32Window(f);
                case GLFW.GLFW_PLATFORM_X11 -> GLFWNativeX11.glfwGetX11Window(f);
                default -> 0;
            };
            return id == 0 ? null : "window:" + id + ":0";
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static String text(JsonObject o, String feld) {
        return o.get(feld) instanceof JsonPrimitive p ? p.getAsString() : "";
    }

    private static int zahl(JsonObject o, String feld) {
        return o.get(feld) instanceof JsonPrimitive p && p.isNumber() ? p.getAsInt() : 0;
    }
}
