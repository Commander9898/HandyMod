package de.ja45.handy.erweiterung.update;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import java.util.List;
import net.minecraft.client.Minecraft;

/** „Was ist neu“: Liste der letzten Versionen und eine Mitteilung beim ersten Start nach einem Update. */
public final class Neuigkeiten {
    /** {@code symbol}: App-Icon neben dem Punkt. */
    public record Punkt(String symbol, String titel, String text) {
    }

    public record Ausgabe(String version, String titel, List<Punkt> punkte) {
    }

    /** Neueste zuerst. */
    public static final List<Ausgabe> ALLE = List.of(
            new Ausgabe("0.23.0", "Wer ist wo?", List.of(
                    new Punkt("app_serverinfo", "Wo die Spieler sind", "Server-Info, „Wer ist online?“: bei jedem Spieler steht, wo er ist, wie weit weg und in welcher Richtung."),
                    new Punkt("app_serverinfo", "Nah und fern", "In deiner Nähe genau, bis etwa 330 Blöcke auf 16 Blöcke genau, dahinter nur die Richtung. Mehr verrät der Server nicht."),
                    new Punkt("app_messenger", "Freunde immer genau", "Wer seinen Standort im Messenger teilt und auf demselben Server ist, steht genau in der Liste."),
                    new Punkt("app_karte", "Karten-Widget", "Der Pfeil zum Ziel auf dem Startbildschirm zeigte zur Seite statt zum Ziel."))),
            new Ausgabe("0.22.1", "Tippen und Antippen", List.of(
                    new Punkt("app_discord", "Löschen geht wieder", "Rücktaste, Entf, Pfeile und Kürzel wie Strg+A und Strg+V kamen unter Windows in keiner Web-App an. Emojis gehen jetzt auch."),
                    new Punkt("app_discord", "„Ich bin kein Roboter“", "Das Kästchen lässt sich anklicken, auch Schiebe-Puzzles und Textfelder darin."),
                    new Punkt("app_discord", "Zurück und Regler", "In den Einstellungen geht es Ebene für Ebene zurück, und alle Regler lassen sich ziehen."),
                    new Punkt("app_browser", "Ziehen im Browser", "Schieberegler, Karten und Puzzles lassen sich im Browser ziehen."))),
            new Ausgabe("0.22.0", "Discord", List.of(
                    new Punkt("app_discord", "Discord als App", "Im AppStore unter „Freunde“ laden. Das echte Discord mit deinem Konto: Server, Nachrichten, Sprachkanäle und Streams."),
                    new Punkt("app_discord", "Anmelden per QR-Code", "Auf der Anmeldeseite unten antippen und mit der Discord-App auf deinem echten Handy scannen."),
                    new Punkt("app_discord", "Hochkant oder quer", "Unten auf die drei Punkte. Im Vollbild erscheint links ein Knopf zum Drehen."),
                    new Punkt("app_discord", "Handy weg, Gespräch bleibt", "Du bleibst im Sprachkanal, Streams laufen klein weiter, neue Nachrichten kommen als Mitteilung."),
                    new Punkt("app_discord", "Selbst übertragen", "Nur Minecraft oder den ganzen Bildschirm. Das Handy fragt vorher."),
                    new Punkt("app_einstellungen", "Tasten für Mikrofon und Ton", "In den Tasteneinstellungen von Minecraft unter „Handy – Erweiterung“."))),
            new Ausgabe("0.21.1", "TikTok läuft richtig", List.of(
                    new Punkt("app_tiktok", "Bild und Ton von Anfang an", "Oft lief nur der Ton, und wenn Minecraft den PC auslastete, lud es ewig. Beides ist behoben."),
                    new Punkt("app_tiktok", "Kein Warten beim Öffnen", "Sobald du das Handy in der Hand hast, lädt TikTok schon, still im Hintergrund."),
                    new Punkt("app_tiktok", "Passt wieder aufs Handy", "TikTok hat seine Seite umgebaut. Knöpfe, Kommentare und Profil sitzen wieder richtig, alles in Dunkel."),
                    new Punkt("app_tiktok", "Suchen", "Die Lupe öffnet eine eigene Suchleiste, du kannst gleich lostippen."),
                    new Punkt("app_youtube", "YouTube und Twitch", "Livestreams kommen besser mit, wenn Minecraft den PC auslastet."))),
            new Ausgabe("0.21.0", "YouTube und Twitch", List.of(
                    new Punkt("app_youtube", "YouTube als App", "Liegt schon auf deinem Startbildschirm: Videos, Shorts, Livestreams, Abos und Kommentare, mit deinem Konto."),
                    new Punkt("app_twitch", "Twitch als App", "Streams mit Chat, Aufzeichnungen, Clips und deine gefolgten Kanäle."),
                    new Punkt("app_youtube", "Vollbild", "Das Handy legt sich quer. Ziehen schiebt es überallhin, das Mausrad ändert die Größe, Rechtsklick geht zurück."),
                    new Punkt("app_twitch", "Kleines Fenster", "Steckst du das Handy weg, läuft das Video klein weiter. Mit der Alt-Taste verschiebst oder schließt du es."),
                    new Punkt("app_musik", "Minecraft wird leiser", "Solange ein Video mit Ton läuft. Abschalten: in der App unten auf die drei Punkte."),
                    new Punkt("app_browser", "Livestreams im Browser", "Streams und Mediatheken, die vorher nur einen Fehler zeigten, laufen jetzt auch dort."),
                    new Punkt("app_tiktok", "Videoanfang fehlt nicht mehr", "Bei TikTok und im Browser fehlten oft die ersten Sekunden."))),
            new Ausgabe("0.20.1", "Feinschliff", List.of(
                    new Punkt("app_einstellungen", "Schärfere kleine Schrift", "Kleine Beschriftungen verlieren bei kleiner GUI-Größe keine Buchstabenteile mehr."),
                    new Punkt("app_messenger", "Chat bleibt lesbar", "Arm und Handy verdecken keine Chat-Nachrichten mehr."),
                    new Punkt("app_uhr", "Widgets und Knöpfe", "Nichts läuft mehr über den Rand, und durch „Neu“ bei Block Blast geht kein Strich mehr."),
                    new Punkt("app_karte", "Ziel-Pfeil", "Bei zwei Bossleisten rutscht er darunter, statt sie zu verdecken."))),
            new Ausgabe("0.20.0", "TikTok", List.of(
                    new Punkt("app_tiktok", "TikTok als App", "Liegt schon auf deinem Startbildschirm. Hochwischen zeigt das nächste Video, zweimal tippen gibt ein Herz."),
                    new Punkt("app_tiktok", "Mit deinem Konto", "Unten auf „Profil“ tippen. Am schnellsten: den QR-Code mit der TikTok-App auf deinem echten Handy scannen."),
                    new Punkt("app_tiktok", "Videos sind sofort da", "Die nächsten Videos laden schon, während du noch schaust."),
                    new Punkt("app_browser", "Videos im Browser", "Sie starten viel früher, Spulen geht, und TikTok zeigt dort keine Fehler mehr."))),
            new Ausgabe("0.19.0", "Apps aus anderen Mods", List.of(
                    new Punkt("app_appstore", "Addons", "Andere Mods können jetzt eigene Apps aufs Handy bringen. Sie erscheinen von selbst, sobald die Mod installiert ist."),
                    new Punkt("app_einstellungen", "Module steuern", "In einer Addon-App schaltest du Module an und aus und änderst alle Einstellungen."),
                    new Punkt("app_appstore", "Auch in der Suche", "Die Lupe auf dem Startbildschirm findet auch die Module aus Addon-Apps."),
                    new Punkt("app_messenger", "Gruppenanruf", "Legen alle gleichzeitig auf, bleibt im Chat nicht mehr „Anruf läuft“ stehen."))),
            new Ausgabe("0.18.0", "Bildschirm teilen", List.of(
                    new Punkt("app_messenger", "Bildschirm teilen", "Im Anruf auf „Teilen“ tippen: Deine Freunde sehen, was du in Minecraft siehst."),
                    new Punkt("app_messenger", "Groß zuschauen", "Teilt ein Freund, zeig seinen Bildschirm groß im Spiel, auch mit geschlossenem Handy."),
                    new Punkt("app_kamera", "Kamera mit Shadern", "Bei wenigen Bildern pro Sekunde blieb der Sucher schwarz. Das ist behoben."),
                    new Punkt("app_messenger", "Kamera dazuschalten", "Aus einem Sprachanruf wird mit einem Tipp ein Videoanruf."),
                    new Punkt("app_messenger", "Chat bleibt an", "Anrufe über den Server sparen Daten, bevor das Monats-Kontingent leer ist."),
                    new Punkt("app_messenger", "Ruckelt es?", "In der Anrufliste kannst du ein Protokoll kopieren, das zeigt, woran es lag."))),
            new Ausgabe("0.17.0", "Bessere Anrufe", List.of(
                    new Punkt("app_messenger", "Scharfe Videoanrufe", "Bis 720×1280 Pixel und 60 Bilder pro Sekunde statt 270×480 mit 15."),
                    new Punkt("app_messenger", "Direkt verbunden", "Anrufe mit Freunden laufen von PC zu PC. Abschalten: Messenger-Einstellungen."),
                    new Punkt("app_messenger", "Klarer Ton", "Volle Klangqualität und weniger Verzögerung."),
                    new Punkt("app_kamera", "Kamera läuft weiter", "Dein Freund sieht dich auch, wenn dein Handy zu ist."),
                    new Punkt("app_messenger", "Qualität sehen", "Tippe im Anruf auf das kleine Schild unter dem Namen."))),
            new Ausgabe("0.16.0", "Dein Arm hält das Handy", List.of(
                    new Punkt("app_kamera", "Selfies mit Arm", "Dein Arm streckt sich zur Kamera und du schaust in die Linse."),
                    new Punkt("app_messenger", "Auch im Videoanruf", "Deine Freunde sehen dich genauso."),
                    new Punkt("app_kamera", "Selfie-Winkel", "Im Sucher ziehen bewegt das Handy um dein Gesicht."),
                    new Punkt("app_einstellungen", "F5-Ansicht", "Deine Figur hält das Handy in der Hand, mit echtem Bildschirm."),
                    new Punkt("app_kamera", "Kamera repariert", "Kein schwarzer Streifen mehr am Horizont."))),
            new Ausgabe("0.15.0", "Messenger, Suche und neue Spiele", List.of(
                    new Punkt("app_messenger", "Antworten, reagieren, löschen", "Tippe im Chat auf eine Nachricht."),
                    new Punkt("app_messenger", "Anrufliste", "Verpasste Anrufe siehst du im Chat und über das Hörer-Symbol."),
                    new Punkt("app_messenger", "Spielt zusammen", "Über das + im Chat: 4 gewinnt und Tic-Tac-Toe gegen Freunde."),
                    new Punkt("app_messenger", "Standort senden", "Auch über das +. Wer ihn antippt, hat ihn als Ziel."),
                    new Punkt("app_karte", "Pfeil zum Ziel", "Zeigt dir im Spiel den Weg, auch wenn das Handy zu ist."),
                    new Punkt("app_appstore", "Suche", "Lupe unten auf dem Startbildschirm: Apps, Freunde, Notizen, Rezepte – sogar Rechnungen."),
                    new Punkt("app_snake", "Snake", "Äpfel fressen und nicht gegen die Wand."),
                    new Punkt("app_2048", "2048", "Gleiche Zahlen zusammenschieben."),
                    new Punkt("app_einstellungen", "Apps stumm schalten", "In den Einstellungen unter Mitteilungen."),
                    new Punkt("app_einstellungen", "Viele Fehler behoben", "Nachrichten gehen nicht mehr verloren, das Mob-Radar zeigt richtig herum und mehr."))),
            new Ausgabe("0.14.0", "Pixelgram", List.of(
                    new Punkt("app_pixelgram", "Pixelgram", "Fotos posten, liken und kommentieren."))));

    private static boolean offen;
    private static long seit;

    private Neuigkeiten() {
    }

    /** @param schonBenutzt gab es die Mod vor diesem Start schon (sonst ist für den Spieler ja alles neu)? */
    public static void initialisieren(boolean schonBenutzt) {
        String version = AutoUpdate.version();
        offen = zeigen(AutoUpdate.neuigkeitenGesehen(), schonBenutzt, version) && ausgabe(version) != null;
        if (!offen && !version.equals(AutoUpdate.neuigkeitenGesehen())) {
            AutoUpdate.neuigkeitenGesehen(version);
        }
    }

    static boolean zeigen(String gesehen, boolean schonBenutzt, String version) {
        return gesehen == null ? schonBenutzt : Version.neuer(version, gesehen);
    }

    /** Neuigkeiten zu dieser Version; bei einer kleinen Fehlerbehebung (0.15.1) die der großen (0.15.0). */
    public static Ausgabe ausgabe(String version) {
        int[] v = Version.teile(version);
        for (Ausgabe a : ALLE) {
            int[] w = Version.teile(a.version());
            if (v.length >= 2 && v[0] == w[0] && v[1] == w[1]) {
                return a;
            }
        }
        return null;
    }

    /** Jeden Client-Tick: kurz nach dem Betreten einer Welt einmal Bescheid sagen. */
    public static void tick() {
        if (!offen) {
            return;
        }
        long jetzt = System.currentTimeMillis();
        if (Minecraft.getInstance().player == null) {
            seit = jetzt;
            return;
        }
        if (seit == 0) {
            seit = jetzt;
        }
        if (jetzt - seit > 6000) {
            offen = false;
            String v = AutoUpdate.version();
            AutoUpdate.neuigkeitenGesehen(v);
            Mitteilungen.hinzufuegen("Update", "app_appstore", "HandyMod " + v + " ist da", "Antippen: Was ist neu?",
                    () -> HandyIntegration.oeffnen(new NeuigkeitenSeite()));
        }
    }

    /** Für Tests. */
    public static void testOffen() {
        offen = true;
        seit = 0;
    }
}
