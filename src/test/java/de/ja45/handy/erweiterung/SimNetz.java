package de.ja45.handy.erweiterung;

import de.ja45.handy.erweiterung.familylink.FamilyLinkDienst;
import de.ja45.handy.erweiterung.familylink.Hinweis;
import de.ja45.handy.erweiterung.networking.Transport;
import de.ja45.handy.erweiterung.storage.FamilyLinkDaten;
import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Simuliert einen Minecraft-Server, auf dem mehrere Clients mit der Erweiterung spielen.
 * Private Nachrichten werden wie bei Paper/Essentials als "[A -> mir] text" zugestellt
 * und zusätzlich als Echo an den Absender ("[mir -> B] text").
 */
public final class SimNetz {
    public long zeit = 1_700_000_000_000L;
    public final Set<String> online = new HashSet<>();
    public final Map<String, Client> clients = new HashMap<>();
    /** Alles, was ein Mensch im Chat sehen würde. */
    public final List<String> sichtbarerChat = new ArrayList<>();
    public int gesendet;
    public final Map<String, Integer> gesendetVon = new HashMap<>();

    boolean onlineIgnoreCase(String n) {
        for (String o : online) {
            if (o.equalsIgnoreCase(n)) {
                return true;
            }
        }
        return false;
    }

    Client clientIgnoreCase(String n) {
        for (Client c : clients.values()) {
            if (c.name.equalsIgnoreCase(n)) {
                return c;
            }
        }
        return null;
    }
    public boolean vanillaFormat;

    public final class Client implements Transport {
        public final String name;
        public final Path ordner;
        public final List<Hinweis> hinweise = new ArrayList<>();
        public JsonDatei<FamilyLinkDaten> datei;
        public FamilyLinkDaten daten;
        public FamilyLinkDienst dienst;

        Client(String name, Path ordner) {
            this.name = name;
            this.ordner = ordner;
            starten();
        }

        /** Simuliert einen Neustart des Spiels: alles aus der Datei neu laden. */
        public void starten() {
            datei = new JsonDatei<>(ordner.resolve(name + "-familylink.json"), FamilyLinkDaten.class, FamilyLinkDaten::new);
            daten = datei.laden();
            dienst = new FamilyLinkDienst(this, () -> zeit, daten, () -> datei.speichern(daten), hinweise::add);
        }

        @Override
        public String meinName() {
            return online.contains(name) ? name : null;
        }

        @Override
        public boolean istOnline(String n) {
            return meinName() != null && onlineIgnoreCase(n);
        }

        @Override
        public boolean senden(String empfaenger, String zeile) {
            if (!online.contains(name) || !onlineIgnoreCase(empfaenger)) {
                return false;
            }
            gesendet++;
            gesendetVon.merge(name, 1, Integer::sum);
            Client ziel = clientIgnoreCase(empfaenger);
            String eingang = vanillaFormat ? name + " whispers to you: " + zeile : "[" + name + " -> mir] " + zeile;
            String echo = vanillaFormat ? "You whisper to " + empfaenger + ": " + zeile : "[mir -> " + empfaenger + "] " + zeile;
            if (!dienst.verarbeiten(echo, vanillaFormat ? name : null)) {
                sichtbarerChat.add(name + " sieht: " + echo);
            }
            if (ziel != null) {
                if (!ziel.dienst.verarbeiten(eingang, vanillaFormat ? name : null)) {
                    sichtbarerChat.add(empfaenger + " sieht: " + eingang);
                }
            } else {
                sichtbarerChat.add(empfaenger + " (ohne Mod) sieht: " + eingang);
            }
            return true;
        }

        public String letzterHinweis() {
            return hinweise.isEmpty() ? "" : hinweise.get(hinweise.size() - 1).text();
        }
    }

    public Client client(String name, Path ordner) {
        Client c = new Client(name, ordner);
        clients.put(name, c);
        online.add(name);
        return c;
    }

    /** Lässt die Zeit laufen und tickt alle Clients (50 ms pro Tick). */
    public void laufen(long ms) {
        long ende = zeit + ms;
        while (zeit < ende) {
            zeit += 50;
            for (Client c : clients.values()) {
                if (online.contains(c.name)) {
                    c.dienst.tick();
                }
            }
        }
    }

    public void offline(String name) {
        online.remove(name);
        Client c = clients.get(name);
        if (c != null) {
            c.dienst.beimVerlassen();
        }
    }

    public void onlineGehen(String name) {
        online.add(name);
        Client c = clients.get(name);
        if (c != null) {
            c.dienst.beimBetreten();
        }
    }

    public static String klein(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
