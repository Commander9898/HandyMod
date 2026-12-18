package de.ja45.handy.erweiterung.update;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * Kleines Hilfsprogramm ohne Fenster (läuft mit {@code javaw}): wartet, bis Minecraft beendet ist, ersetzt dann
 * die alte HandyMod-JAR durch die neue und beendet sich. Nutzt nur Java selbst – keine Minecraft-Klassen,
 * keine Eingabeaufforderung.
 *
 * Aufruf: {@code UpdateHelfer <minecraft-pid> <alte.jar> <neue.jar.neu> <ziel.jar>}
 */
public final class UpdateHelfer {
    private UpdateHelfer() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 4) {
            return;
        }
        long pid = Long.parseLong(args[0]);
        Path alt = Path.of(args[1]);
        Path neu = Path.of(args[2]);
        Path ziel = Path.of(args[3]);
        Optional<ProcessHandle> mc = ProcessHandle.of(pid);
        if (mc.isPresent()) {
            try {
                mc.get().onExit().get(10, java.util.concurrent.TimeUnit.MINUTES);
            } catch (Exception ignored) {
                // weiter versuchen
            }
        }
        // Windows gibt die Datei manchmal erst kurz nach dem Prozessende frei
        for (int i = 0; i < 60; i++) {
            try {
                if (!alt.equals(ziel)) {
                    Files.deleteIfExists(alt);
                }
                Files.move(neu, ziel, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (Exception e) {
                Thread.sleep(500);
            }
        }
    }
}
