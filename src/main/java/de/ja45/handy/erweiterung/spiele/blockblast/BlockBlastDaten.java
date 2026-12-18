package de.ja45.handy.erweiterung.spiele.blockblast;

/** Gespeicherter Spielstand und Rekord (blockblast.json). */
public final class BlockBlastDaten {
    public int version = 1;
    public int rekord;
    public int spiele;
    /** 64 Felder, 0 = leer, 1..7 = Farbe. Null = kein laufendes Spiel. */
    public int[] feld;
    public String[] angebotFormen;
    public int[] angebotFarben;
    public int punkte;
    public int combo;
    public int zuegeOhneLeeren;
    public boolean vorbei;
}
