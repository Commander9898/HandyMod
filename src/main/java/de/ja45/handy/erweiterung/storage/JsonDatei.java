package de.ja45.handy.erweiterung.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lädt und speichert ein Objekt als JSON. Gespeichert wird zuerst in eine Temp-Datei, die dann
 * atomar umbenannt wird – so bleibt bei einem Absturz die alte Datei intakt.
 * Eine kaputte Datei wird als *.kaputt gesichert und durch Standardwerte ersetzt.
 */
public final class JsonDatei<T> {
    private static final Logger LOG = LoggerFactory.getLogger("HandyErweiterung");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final Path datei;
    private final Class<T> typ;
    private final Supplier<T> standard;

    public JsonDatei(Path datei, Class<T> typ, Supplier<T> standard) {
        this.datei = datei;
        this.typ = typ;
        this.standard = standard;
    }

    public Path pfad() {
        return datei;
    }

    public T laden() {
        if (!Files.isRegularFile(datei)) {
            return standard.get();
        }
        try (Reader r = Files.newBufferedReader(datei, StandardCharsets.UTF_8)) {
            T wert = GSON.fromJson(r, typ);
            return wert != null ? wert : standard.get();
        } catch (IOException | JsonParseException e) {
            LOG.warn("[HandyErweiterung] {} ist nicht lesbar, verwende Standardwerte: {}", datei.getFileName(), e.toString());
            try {
                Files.copy(datei, datei.resolveSibling(datei.getFileName() + ".kaputt"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // Sicherung ist nur ein Bonus.
            }
            return standard.get();
        }
    }

    public boolean speichern(T wert) {
        try {
            Files.createDirectories(datei.getParent());
            Path tmp = datei.resolveSibling(datei.getFileName() + ".tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(wert, typ, w);
            }
            try {
                Files.move(tmp, datei, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, datei, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            LOG.error("[HandyErweiterung] Konnte {} nicht speichern", datei, e);
            return false;
        }
    }
}
