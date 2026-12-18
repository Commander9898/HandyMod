package de.ja45.handy.erweiterung.spiele.blockblast;

import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.util.Random;

/** Hält das laufende Spiel, damit es beim Schließen des Handys erhalten bleibt, und speichert es. */
public final class BlockBlast {
    public static final String APP_ID = "blockblast";

    private static JsonDatei<BlockBlastDaten> datei;
    private static BlockBlastDaten daten;
    private static BlockBlastSpiel spiel;

    private BlockBlast() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("blockblast.json"), BlockBlastDaten.class, BlockBlastDaten::new);
        daten = datei.laden();
        spiel = new BlockBlastSpiel(new Random());
        spiel.laden(daten);
    }

    public static BlockBlastSpiel spiel() {
        return spiel;
    }

    public static int spieleGesamt() {
        return daten == null ? 0 : daten.spiele;
    }

    /** Nach jedem Zug aufrufen. */
    public static void speichern() {
        if (datei != null && spiel != null) {
            datei.speichern(spiel.speichern(daten));
        }
    }

    public static void neuesSpiel() {
        spiel.neuStarten();
        daten.spiele++;
        speichern();
    }
}
