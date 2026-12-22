package de.ja45.handy.erweiterung.update;

/** update.json */
public final class UpdateDaten {
    public int version = 1;
    /** Automatisch nach Updates suchen und installieren. */
    public boolean an = true;
    /** Version, deren Neuigkeiten schon gezeigt wurden (null = noch nie gemerkt). */
    public String gesehen;
}
