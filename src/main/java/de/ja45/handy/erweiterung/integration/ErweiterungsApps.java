package de.ja45.handy.erweiterung.integration;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.appstore.AppInstallationen;
import de.ja45.handy.erweiterung.appstore.AppRegistry;
import de.ja45.handy.erweiterung.appstore.HandyApp;
import de.ja45.handy.erweiterung.appstore.ui.AppStoreSeite;
import de.ja45.handy.erweiterung.familylink.FamilyLink;
import de.ja45.handy.erweiterung.familylink.ui.FamilyLinkSeite;
import de.ja45.handy.erweiterung.appstore.EinfacheApp;
import de.ja45.handy.erweiterung.spiele.blockblast.BlockBlast;
import de.ja45.handy.erweiterung.spiele.flatterhuhn.FlatterhuhnSeite;
import de.ja45.handy.erweiterung.spiele.memory.MemorySeite;
import de.ja45.handy.erweiterung.spiele.minesweeper.MinesweeperSeite;
import de.ja45.handy.erweiterung.spiele.blockblast.BlockBlastSeite;
import de.ja45.handy.erweiterung.storage.AppDaten;
import de.ja45.handy.erweiterung.storage.JsonDatei;
import de.ja45.handy.mod.ui.Seite;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * Zentrale Registrierung aller Erweiterungs-Apps.
 *
 * Eine neue App hinzufügen:
 * <ol>
 *   <li>Klasse anlegen, die {@link HandyApp} implementiert.</li>
 *   <li>Eine {@link Seite} für die App schreiben.</li>
 *   <li>Hier in {@link #registrieren()} eine Zeile {@code app(new MeineApp(), MeineSeite::new);} ergänzen.</li>
 *   <li>Icon nach assets/handymod/textures/gui/&lt;symbol&gt;.png legen (64×64).</li>
 * </ol>
 */
public final class ErweiterungsApps {
    public static final String APPSTORE_ID = "appstore";

    private static final AppRegistry REGISTRY = new AppRegistry();
    private static final Map<String, Supplier<Seite>> SEITEN = new HashMap<>();
    private static AppInstallationen installationen;
    private static JsonDatei<AppDaten> datei;

    private ErweiterungsApps() {
    }

    public static void initialisieren(Path ordner) {
        registrieren();
        datei = new JsonDatei<>(ordner.resolve("apps.json"), AppDaten.class, AppDaten::new);
        AppDaten daten = datei.laden();
        installationen = new AppInstallationen(REGISTRY, daten, () -> datei.speichern(daten), System::currentTimeMillis);
        installationen.beiDeinstallation = a -> de.ja45.handy.erweiterung.ui.AppWechsel.vergessen(a.symbol());
        installationen.startBenachrichtigen();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            for (String id : installationen.tick()) {
                REGISTRY.app(id).ifPresent(a -> HandyErweiterung.LOG.info("[HandyErweiterung] {} installiert", a.name()));
            }
        });
    }

    /** Hier werden alle Apps eingetragen. */
    private static void registrieren() {
        app(new AppStoreApp(), AppStoreSeite::new);
        app(new FamilyLinkApp(), FamilyLinkSeite::new);
        app(new BlockBlastApp(), BlockBlastSeite::new);
        app(spiel("flatterhuhn", "Flatterhuhn", "Flattern, ausweichen, Rekord jagen",
                "Tippe, damit das Huhn flattert, und fliege durch die Lücken zwischen den Steinsäulen. Jede Säule "
                        + "gibt einen Punkt, Boden und Säulen beenden den Flug. Tastatur: Leertaste.", "1,9 MB", 1800),
                FlatterhuhnSeite::new);
        app(spiel("memory", "Memory", "Paare mit Minecraft-Gegenständen",
                "Decke immer zwei Karten auf und finde alle Paare – Diamant, Kuchen, TNT und mehr. Drei Stufen "
                        + "(16, 20 und 24 Karten), mit Zügen, Zeit und Bestwert pro Stufe.", "1,2 MB", 1400),
                MemorySeite::new);
        app(spiel("minesweeper", "Minesweeper", "Minen finden, ohne zu explodieren",
                "Decke alle Felder ohne Mine auf. Zahlen zeigen, wie viele Minen daneben liegen. Mit dem "
                        + "Fahnen-Modus markierst du Minen, Tippen auf eine Zahl mit passenden Fahnen deckt den Rest auf. "
                        + "Der erste Tipp ist immer sicher. Drei Stufen mit Bestzeit.", "0,9 MB", 1400),
                MinesweeperSeite::new);

        app(neuesSpiel("snake", "Snake", "Äpfel fressen, länger werden",
                "Der Klassiker: Lenke die Schlange zu den Äpfeln. Mit jedem Apfel wird sie länger und schneller. Wand und eigener "
                        + "Schwanz beenden das Spiel. Pfeiltasten, WASD oder das Steuerkreuz, Leertaste = Pause.", "0,7 MB", 1100),
                de.ja45.handy.erweiterung.spiele.snake.SnakeSeite::new);
        app(neuesSpiel("2048", "2048", "Gleiche Zahlen zusammenschieben",
                "Schiebe alle Steine in eine Richtung – zwei gleiche werden zu einem doppelt so großen. Schaffst du die 2048? "
                        + "Pfeiltasten, WASD oder mit der Maus ziehen. Dein Spielstand bleibt gespeichert.", "0,6 MB", 1000),
                de.ja45.handy.erweiterung.spiele.zwei048.Seite2048::new);

        app(new de.ja45.handy.erweiterung.appstore.NeueApp(de.ja45.handy.erweiterung.pixelgram.Pixelgram.APP_ID, "Pixelgram", "Fotos posten, liken, kommentieren",
                "Wie Instagram, nur im Handy: Mach ein Foto mit der Snap-Kamera (mit Filtern, Stickern und Text) oder nimm eins aus "
                        + "der Galerie und poste es mit Bildunterschrift. Alle, die die HandyMod haben und mit demselben Server verbunden "
                        + "sind, sehen deine Beiträge – nicht nur Freunde – und können sie liken (auch per Doppelklick) und kommentieren. "
                        + "Im Profil stehen deine Beschreibung und alle deine Beiträge. Unpassendes kannst du melden.",
                de.ja45.handy.erweiterung.pixelgram.Pixelgram.SYMBOL, HandyErweiterung.version(), "2,6 MB", "Freunde", 1800,
                () -> oeffnen(de.ja45.handy.erweiterung.pixelgram.Pixelgram.APP_ID)),
                de.ja45.handy.erweiterung.pixelgram.PixelgramSeite::new);
        app(new de.ja45.handy.erweiterung.appstore.NeueApp(de.ja45.handy.erweiterung.tiktok.TikTok.APP_ID, "TikTok", "TikTok mit deinem eigenen Konto",
                "TikTok im Handyformat: Videos im Vollbild, wischen zum nächsten, Doppeltipp für ein Herz, Kommentare, Suche, Postfach "
                        + "und Profil. Du meldest dich auf TikToks eigener Seite an, am schnellsten per QR-Code mit der TikTok-App. Die "
                        + "HandyMod sieht dein Passwort nicht. Die nächsten Videos werden schon vorbereitet, damit sie sofort laufen. Beim "
                        + "ersten Öffnen lädt die App einmalig Chromium herunter (einige hundert MB). Nicht auf Android. Inoffiziell, "
                        + "nicht von TikTok.",
                de.ja45.handy.erweiterung.tiktok.TikTok.SYMBOL, HandyErweiterung.version(), "0,3 MB", "Freunde", 1500,
                () -> oeffnen(de.ja45.handy.erweiterung.tiktok.TikTok.APP_ID)),
                de.ja45.handy.erweiterung.tiktok.TikTokSeite::new);
        app(video(de.ja45.handy.erweiterung.webapp.WebApps.YOUTUBE, "YouTube mit deinem eigenen Konto",
                "Das echte YouTube im Handyformat: Videos, Shorts, Livestreams, Abos, Suche, Kommentare und deine Playlists. Du meldest dich "
                        + "auf Googles eigener Seite an, die HandyMod sieht dein Passwort nicht. "),
                de.ja45.handy.erweiterung.youtube.YouTubeSeite::new);
        app(video(de.ja45.handy.erweiterung.webapp.WebApps.TWITCH, "Streams und Chat mit deinem eigenen Konto",
                "Das echte Twitch im Handyformat: Livestreams mit Chat, Kategorien, Aufzeichnungen, Clips und die Kanäle, denen du folgst. Du "
                        + "meldest dich auf Twitchs eigener Seite an, die HandyMod sieht dein Passwort nicht. "),
                de.ja45.handy.erweiterung.twitch.TwitchSeite::new);
        app(new EinfacheApp(de.ja45.handy.erweiterung.webapp.WebApps.DISCORD.id, "Discord", "Chatten, sprechen und Streams schauen, mit deinem Konto",
                "Das echte Discord im Handy, ganz ohne zweiten Monitor: Server, Direktnachrichten, Sprachkanäle, Kamera, Streams anschauen und "
                        + "selbst übertragen (nur Minecraft oder den ganzen Bildschirm). Du meldest dich auf Discords eigener Seite an, auch per "
                        + "QR-Code; die HandyMod sieht dein Passwort nicht. Hochkant, quer oder automatisch: unten auf die drei Punkte. Steckst "
                        + "du das Handy weg, bleibst du im Sprachkanal, Streams laufen klein weiter und neue Nachrichten kommen als Mitteilung. "
                        + "Beim ersten Öffnen lädt die App einmalig Chromium herunter (einige hundert MB). Nicht auf Android. Inoffiziell, nicht "
                        + "von Discord.",
                de.ja45.handy.erweiterung.webapp.WebApps.DISCORD.symbol, HandyErweiterung.version(), "0,3 MB", "Freunde", 1600, () -> oeffnen("discord")),
                de.ja45.handy.erweiterung.discord.DiscordSeite::new);
        app(new EinfacheApp("musik", "Musik", "Alle Schallplatten-Lieder, nur für dich",
                "Spielt die Lieder aller Minecraft-Schallplatten ab – nur auf deinem Client, mit Pause, Weiter, Zufall und "
                        + "Wiederholen. Lautstärke über den Regler „Plattenspieler“. Die Hintergrundmusik macht solange Pause.",
                "app_musik", HandyErweiterung.version(), "3,8 MB", "Unterhaltung", 1800, () -> oeffnen("musik")),
                de.ja45.handy.erweiterung.musik.MusikSeite::new);
        app(new EinfacheApp("spotify", "Spotify", "Was du gerade auf Spotify hörst",
                "Zeigt das Lied, das die Spotify-App auf diesem Computer gerade spielt – mit Pause, Weiter und Zurück, "
                        + "auch auf dem Sperrbildschirm. Unter Linux mit Cover und Fortschritt (braucht playerctl), unter Windows "
                        + "Titel und Künstler. Spotify auf dem echten Handy oder einem anderen Gerät ist von hier aus nicht sichtbar.",
                "app_spotify", HandyErweiterung.version(), "0,8 MB", "Unterhaltung", 1200, () -> oeffnen("spotify")),
                de.ja45.handy.erweiterung.spotify.SpotifySeite::new);
        app(spass("soundboard", "Soundboard", "Ziegen-Schrei, Creeper, Rülpser & Co.",
                "20 Minecraft-Geräusche auf Knopfdruck – mit lustiger Tonhöhe, wenn du willst. Nur du hörst sie.", "1,1 MB", 900),
                de.ja45.handy.erweiterung.spass.SoundboardSeite::new);
        app(spass("wuerfel", "Würfel & Münze", "Würfeln oder eine Münze werfen",
                "Bis zu drei Würfel mit Summe oder eine Münze: Kopf oder Zahl? Für Entscheidungen und Brettspiel-Abende im Spiel.", "0,2 MB", 600),
                de.ja45.handy.erweiterung.spass.WuerfelSeite::new);
        app(spass("orakel", "Orakel", "Die magische Kugel weiß alles",
                "Stell eine Ja/Nein-Frage, schüttle die Kugel und lies die Antwort. Garantiert ohne Gewähr.", "0,3 MB", 600),
                de.ja45.handy.erweiterung.spass.OrakelSeite::new);
        app(spass("haustier", "Haustier", "Dein Axolotl im Handy",
                "Ein kleines Axolotl, das gefüttert und gestreichelt werden will. Hunger und Laune sinken mit der Zeit – es meldet sich, "
                        + "wenn es Hunger hat.", "1,4 MB", 1000),
                de.ja45.handy.erweiterung.spass.Haustier::new);
        app(spass("keks", "Keks-Klicker", "Klicken, backen, reich werden",
                "Tippe auf den Keks, kaufe Omas, Farmen und Fabriken, die von selbst weiterbacken – auch während du spielst.", "0,9 MB", 900),
                de.ja45.handy.erweiterung.spass.KeksKlicker::new);
        app(spass("radar", "Mob-Radar", "Mobs in deiner Nähe als Punkte",
                "Zeigt Lebewesen in der Nähe, die dein Spiel ohnehin kennt, als Radar – feindliche rot, friedliche grün, Spieler blau.", "0,6 MB",
                800), de.ja45.handy.erweiterung.spass.MobRadar::new);
        app(spass("schritte", "Schrittzähler", "Wie weit du heute gelaufen bist",
                "Zählt die Blöcke, die du zu Fuß läufst, mit Tagesziel und Wochenverlauf.", "0,4 MB", 700),
                de.ja45.handy.erweiterung.spass.Schrittzaehler::new);
        app(werkzeug("bauliste", "Bauliste", "Was du für dein Bauprojekt noch brauchst",
                "Lege Projekte an und trag Items mit Menge ein. Was schon im Inventar ist, wird automatisch abgehakt – mit "
                        + "Anzeige in Stacks und Shulkerkisten.", "0,6 MB", 900),
                de.ja45.handy.erweiterung.werkzeuge.bauliste.BaulisteSeite::new);
        app(werkzeug("farm", "Farm-Rechner", "Wie viel deine Farm pro Stunde bringt",
                "Miss den Ertrag über dein Inventar oder eine Truhe, berechne Zuckerrohr-, Kaktus-, Bambus- und Seetangfarmen "
                        + "aus dem Random Tick oder rechne deine eigene Farm durch.", "0,5 MB", 900),
                de.ja45.handy.erweiterung.werkzeuge.farm.FarmSeite::new);
        app(werkzeug("tod", "Todes-App", "Wo du gestorben bist – mit Item-Timer",
                "Merkt sich jeden Tod mit Ort und Dimension, zeigt Richtung und Entfernung und zählt, wie lange deine Items "
                        + "noch liegen (5 Minuten, solange der Bereich geladen ist).", "0,4 MB", 800),
                de.ja45.handy.erweiterung.werkzeuge.tod.TodSeite::new);
        app(werkzeug("notizen", "Notizen", "Notizblock, auch aus Büchern und Schildern",
                "Schreib Notizen mit mehreren Zeilen. Den Text eines Buchs in der Hand oder des Schilds, das du anschaust, "
                        + "kannst du direkt übernehmen.", "0,4 MB", 800),
                de.ja45.handy.erweiterung.werkzeuge.notizen.NotizenSeite::new);
        app(werkzeug("serverinfo", "Server-Info", "Ping, Spieler, TPS und Online-Zeit",
                "Zeigt deinen Ping, wie viele Spieler online sind, eine TPS-Schätzung mit Verlauf und wie lange du schon "
                        + "auf dem Server bist.", "0,4 MB", 800),
                de.ja45.handy.erweiterung.werkzeuge.serverinfo.ServerInfoSeite::new);
        app(werkzeug("uhr", "Uhr", "Wecker, Stoppuhr und Timer",
                "Wecker zur Minecraft-Zeit (z. B. bei Sonnenuntergang) oder zur echten Uhrzeit, Stoppuhr mit Runden und Timer. "
                        + "Klingelt auch, wenn das Handy zu ist – mit Ton und Hinweis oben rechts.", "0,6 MB", 900),
                de.ja45.handy.erweiterung.werkzeuge.uhr.UhrSeite::new);
        app(werkzeug("karte", "Karte", "Minikarte und Wegpunkte",
                "Zeigt die Umgebung von oben aus den geladenen Chunks, deine Koordinaten und Blickrichtung. Speichere "
                        + "Orte als Wegpunkte, setze eines als Ziel und folge dem Pfeil. Wegpunkte werden pro Welt bzw. "
                        + "Server gespeichert, Nether-Koordinaten werden automatisch umgerechnet.", "1,4 MB", 1500),
                de.ja45.handy.erweiterung.werkzeuge.karte.KarteSeite::new);
        app(werkzeug("rezepte", "Rezepte", "Crafting-Rezepte und Mengenrechner",
                "Durchsuche deine freigeschalteten Rezepte (Werkbank, Ofen, Steinsäge), sieh das Gitter und rechne aus, "
                        + "wie viele Zutaten du für 64 oder mehr Stück brauchst. Zeigt nur Rezepte aus deinem "
                        + "Rezeptbuch – mehr kennt der Client nicht.", "2,1 MB", 1600),
                de.ja45.handy.erweiterung.werkzeuge.rezepte.RezepteSeite::new);
        app(werkzeug("wetter", "Wetter", "Spielzeit, Wetter und Mondphase",
                "Uhrzeit und Tag der Welt, aktuelles Wetter, Mondphase und wann es Nacht wird. Sagt dir, ob du "
                        + "schlafen kannst und ob draußen Monster spawnen.", "0,7 MB", 1100),
                de.ja45.handy.erweiterung.werkzeuge.zeit.WetterSeite::new);
        app(werkzeug("browser", "Browser", "Echtes Internet im Handy (Chromium)",
                "Ein richtiger Webbrowser auf Chromium-Basis: Adressleiste mit Suche, Zurück/Vor, Lesezeichen, Verlauf "
                        + "und Handy- oder PC-Ansicht. Anmeldungen bleiben gespeichert wie in Chrome. Beim ersten Öffnen "
                        + "lädt der Browser einmalig Chromium herunter (einige hundert MB). Nicht auf Android.", "0,3 MB", 1200),
                de.ja45.handy.erweiterung.browser.BrowserSeite::new);
        app(werkzeug("zaehler", "Zähler", "Zählen mit beliebig vielen Zellen",
                "Lege nummerierte Zellen an (1, 2, 3 …), gib ihnen Namen und zähle mit + und −. Jede Zahl startet bei 0, "
                        + "mit gedrückter Umschalttaste geht es in Zehnerschritten. Alles bleibt gespeichert.", "0,1 MB", 80),
                de.ja45.handy.erweiterung.werkzeuge.zaehler.ZaehlerSeite::new);
        app(werkzeug("visuals", "Visuals", "PvP-Effekte, eigenes HUD und mehr",
                "Jump Circles, Trails, China Hat, Target Render, Treffer-Partikel, Kill-Effekte, Schadenszahlen, Combo-Zähler, "
                        + "frei verschiebbares HUD (Target HUD, Keystrokes, Tränke, Rüstung …), eigenes Fadenkreuz, Hand-Position, "
                        + "eigene Zeit und eigenes Wetter. Alles nur auf deinem Bildschirm.", "0,4 MB", 400),
                de.ja45.handy.erweiterung.visuals.ui.VisualsSeite::new);
        app(werkzeug("fuchszaehler", "Fuchs-Zähler", "Füchse im Chunk zählen",
                "Zählt die Füchse im Chunk, in dem du stehst (rot und Schnee getrennt). Wähle, von welcher bis zu welcher Höhe "
                        + "gezählt wird, und ob die Anzahl über der Hotbar steht oder nur in der App.", "0,1 MB", 60),
                de.ja45.handy.erweiterung.werkzeuge.fuchs.FuchsZaehlerSeite::new);
        app(werkzeug("rechner", "Rechner", "Taschenrechner mit Stack-Umrechnung",
                "Rechnen mit Punkt-vor-Strich, Klammern und Prozent. Zeigt große Zahlen zusätzlich in Stacks, "
                        + "Shulkerkisten und Doppeltruhen. Auch mit der Tastatur bedienbar.", "0,5 MB", 900),
                de.ja45.handy.erweiterung.werkzeuge.rechner.RechnerSeite::new);

        // Apps aus anderen Mods (Einstiegspunkt "handymod-addon", siehe docs/ADDONS.md)
        de.ja45.handy.erweiterung.addons.AddonApps.laden(ErweiterungsApps::app);
    }

    /** Video-App mit echter Webseite: liegt nach dem Update einmal von selbst auf dem Startbildschirm. */
    private static HandyApp video(de.ja45.handy.erweiterung.webapp.WebApp a, String kurz, String lang) {
        return new de.ja45.handy.erweiterung.appstore.NeueApp(a.id, a.name, kurz, lang
                + "Im Vollbild legt sich das Handy auf die lange Seite: ziehen verschiebt es über den ganzen Bildschirm, das Mausrad ändert "
                + "die Größe. Steckst du es weg, läuft das Video in einem kleinen Fenster weiter. Beim ersten Öffnen lädt die App einmalig "
                + "Chromium herunter (einige hundert MB). Nicht auf Android. Inoffiziell, nicht von " + a.name + ".",
                a.symbol, HandyErweiterung.version(), "0,3 MB", "Unterhaltung", 1500, () -> oeffnen(a.id));
    }

    /** Ein Werkzeug in der Kategorie "Werkzeuge"; das Icon heißt app_<id>.png. */
    private static HandyApp werkzeug(String id, String name, String kurz, String lang, String groesse, long downloadMs) {
        return new EinfacheApp(id, name, kurz, lang, "app_" + id, HandyErweiterung.version(), groesse, "Werkzeuge",
                downloadMs, () -> oeffnen(id));
    }

    /** Eine Spaß-App in der Kategorie "Spaß"; das Icon heißt app_<id>.png. */
    private static HandyApp spass(String id, String name, String kurz, String lang, String groesse, long downloadMs) {
        return new EinfacheApp(id, name, kurz, lang, "app_" + id, HandyErweiterung.version(), groesse, "Spaß",
                downloadMs, () -> oeffnen(id));
    }

    /** Ein Spiel in der Kategorie "Spiele"; das Icon heißt app_<id>.png. */
    private static HandyApp spiel(String id, String name, String kurz, String lang, String groesse, long downloadMs) {
        return new EinfacheApp(id, name, kurz, lang, "app_" + id, HandyErweiterung.version(), groesse, "Spiele",
                downloadMs, () -> oeffnen(id));
    }

    /** Neues Spiel: liegt nach dem Update einmal von selbst auf dem Startbildschirm. */
    private static HandyApp neuesSpiel(String id, String name, String kurz, String lang, String groesse, long downloadMs) {
        return new de.ja45.handy.erweiterung.appstore.NeueApp(id, name, kurz, lang, "app_" + id, HandyErweiterung.version(), groesse, "Spiele",
                downloadMs, () -> oeffnen(id));
    }

    private static void app(HandyApp app, Supplier<Seite> seite) {
        REGISTRY.registrieren(app);
        SEITEN.put(app.id(), seite);
    }

    public static AppRegistry registry() {
        return REGISTRY;
    }

    public static AppInstallationen installationen() {
        return installationen;
    }

    public static Supplier<Seite> seite(String id) {
        return SEITEN.get(id);
    }

    /** AppStore + alle installierten Apps, in Registrierungsreihenfolge. */
    public static List<HandyApp> appsFuerStartbildschirm() {
        if (installationen == null) {
            return List.of();
        }
        return new ArrayList<>(installationen.installierteApps());
    }

    public static void oeffnen(String id) {
        Supplier<Seite> s = SEITEN.get(id);
        if (s != null) {
            HandyIntegration.oeffnen(s.get());
        }
    }

    // ------------------------------------------------------------------ App-Beschreibungen

    static final class AppStoreApp implements HandyApp {
        @Override
        public String id() {
            return APPSTORE_ID;
        }

        @Override
        public String name() {
            return "AppStore";
        }

        @Override
        public String kurzbeschreibung() {
            return "Apps entdecken und installieren";
        }

        @Override
        public String beschreibung() {
            return "Hier findest du alle Apps für dein Handy. Lade sie herunter, öffne sie oder entferne sie wieder.";
        }

        @Override
        public String symbol() {
            return "app_appstore";
        }

        @Override
        public String version() {
            return HandyErweiterung.version();
        }

        @Override
        public String groesse() {
            return "0,8 MB";
        }

        @Override
        public String kategorie() {
            return "System";
        }

        @Override
        public boolean entfernbar() {
            return false;
        }

        @Override
        public boolean vorinstalliert() {
            return true;
        }

        @Override
        public void oeffnen() {
            ErweiterungsApps.oeffnen(APPSTORE_ID);
        }
    }

    static final class FamilyLinkApp implements HandyApp {
        @Override
        public String id() {
            return FamilyLink.APP_ID;
        }

        @Override
        public String name() {
            return "Family Link";
        }

        @Override
        public String kurzbeschreibung() {
            return "Verbinde dich mit Freunden per Code";
        }

        @Override
        public String beschreibung() {
            return "Erstelle mit /fam einen Einladungscode. Wer ihn eingibt, stimmt zu, dass du einstellen darfst, "
                    + "ob er abbauen, bauen, rennen, kämpfen, essen und interagieren kann. Die Einschränkungen gelten "
                    + "nur auf dem Client der Person, die zugestimmt hat – sie sieht sie jederzeit und kann sie pausieren "
                    + "oder die Verbindung beenden. Läuft über den Messenger-Server, auf dem Minecraft-Server braucht es kein Plugin.";
        }

        @Override
        public String symbol() {
            return "app_familylink";
        }

        @Override
        public String version() {
            return HandyErweiterung.version();
        }

        @Override
        public String groesse() {
            return "2,4 MB";
        }

        @Override
        public String kategorie() {
            return "Freunde";
        }

        @Override
        public long downloadDauerMs() {
            return 2200;
        }

        @Override
        public void oeffnen() {
            ErweiterungsApps.oeffnen(FamilyLink.APP_ID);
        }

        @Override
        public void beiInstallation() {
            if (FamilyLink.bereit()) {
                FamilyLink.dienst().setAktiv(true);
            }
        }

        @Override
        public void beiDeinstallation() {
            if (FamilyLink.bereit()) {
                FamilyLink.dienst().setAktiv(false);
            }
        }

        @Override
        public void beimStartInstalliert() {
            beiInstallation();
        }
    }

    static final class BlockBlastApp implements HandyApp {
        @Override
        public String id() {
            return BlockBlast.APP_ID;
        }

        @Override
        public String name() {
            return "Block Blast";
        }

        @Override
        public String kurzbeschreibung() {
            return "Blöcke setzen, Reihen sprengen";
        }

        @Override
        public String beschreibung() {
            return "Setze die drei Teile auf das 8×8-Feld. Volle Reihen und Spalten verschwinden. Wer mehrere "
                    + "Linien auf einmal oder hintereinander leert, bekommt Combo-Punkte. Passt kein Teil mehr, ist "
                    + "das Spiel vorbei. Teil antippen, dann aufs Feld tippen – oder 1–3, Pfeiltasten und Enter. "
                    + "Dein Spielstand und dein Rekord werden gespeichert.";
        }

        @Override
        public String symbol() {
            return "app_blockblast";
        }

        @Override
        public String version() {
            return HandyErweiterung.version();
        }

        @Override
        public String groesse() {
            return "3,1 MB";
        }

        @Override
        public String kategorie() {
            return "Spiele";
        }

        @Override
        public long downloadDauerMs() {
            return 2000;
        }

        @Override
        public void oeffnen() {
            ErweiterungsApps.oeffnen(BlockBlast.APP_ID);
        }
    }
}
