# Alle Funktionen im Detail

Neueste zuerst. Ältere Abschnitte beschreiben den Stand der Version, in der etwas dazukam; vieles wurde danach verbessert.
Eine kurze Übersicht steht in der [README](../README.md).

## Discord (0.22.0)

Im AppStore unter „Freunde“ laden. Die App zeigt das echte Discord in seiner schmalen Ansicht: Server, Direktnachrichten, Sprachkanäle,
Kamera, Streams und Einstellungen. Sie ist inoffiziell und kommt nicht von Discord.

- **Anmelden:** auf Discords eigener Seite mit Adresse und Passwort oder unten über **„Mit QR-Code anmelden“** mit der Discord-App auf
  dem echten Handy. Danach springt das Handy von selbst zurück in die Handy-Ansicht. Die Mod sieht kein Passwort, man bleibt auch
  nach einem Neustart angemeldet.
- **Bedienen:** tippen und rollen wie bei YouTube. **Rechtsklick** schließt erst Menüs und Fenster, geht dann zur Kanalliste und zuletzt
  zum Startbildschirm. **Gedrückt halten** öffnet das Menü einer Nachricht, eines Kanals oder eines Streams (dort steht zum Beispiel
  die Lautstärke). Enter schickt ab, Umschalt+Enter macht eine neue Zeile, Esc bricht das Bearbeiten ab und gibt die Tastatur wieder frei.
- **„Ich bin kein Roboter“:** anklicken wie gewohnt. In eingebetteten fremden Seiten gehen auch Ziehen und Tippen; Rechtsklick oder Esc
  gibt die Tastatur wieder frei.
- **Hochkant, Auto, Quer:** im Menü mit den drei Punkten. „Auto“ legt nur das Vollbild quer, die anderen beiden gelten immer. Im
  Vollbild erscheint am linken Rand ein Knopf, der den Stream dreht, sobald die Maus auf dem Handy ist.
- **Handy weg:** Man bleibt im Sprachkanal. Ein kleines Mikrofon unten rechts zeigt das an (grün = an, grau = stumm, rot = du
  überträgst). Schaut man gerade einen Stream, läuft er im kleinen Fenster weiter; der Knopf darin schaltet das eigene Mikrofon stumm.
  „Popout“ in Discord macht dasselbe.
- **Tasten:** Unter Optionen → Steuerung lassen sich „Discord: Mikrofon an/aus“ und „Discord: Ton an/aus“ belegen.
- **Mitteilungen** erscheinen auf dem Handy, Antippen springt zur Nachricht. Dafür muss die App seit dem Start von Minecraft einmal offen
  gewesen sein.
- **Mikrofon, Kamera, Bildschirm:** Das Handy fragt, bevor Discord etwas davon bekommt. Beim Übertragen wählt man „Nur Minecraft“ oder
  „Ganzer Bildschirm“; der Ton des Spiels wird nicht übertragen. Lief der Browser vor dem Laden der App schon, braucht es einmal einen Neustart von
  Minecraft. Alle anderen Webseiten im Handy bleiben von Mikrofon, Kamera und Bildschirm ausgesperrt.
- **Dateien:** Beim Hochladen wählt man ein Bild aus der Handy-Galerie (Fotos, Snaps, Screenshots) oder eine Datei vom PC.
  Heruntergeladenes landet im Ordner „Downloads“ und wird nie von selbst geöffnet.
- **PC-Ansicht:** Suche, angepinnte Nachrichten und anderes, das Discords schmale Ansicht weglässt, gibt es dort. Der Wechsel lädt die
  Seite neu, ein laufender Sprachkanal endet dabei.

Technik: Tasten gehen über `browser/Tastatur.java` direkt an Chromium, denn MCEF liefert sie unter Windows ohne Scancode ab, und alles
außer Buchstaben ging verloren. Aus der Maus macht Chromium in der Handy-Ansicht selbst Berührungen (`webapp/Finger.java`), so kommen sie
auch in eingebetteten Seiten anderer Anbieter als Klick an. `webapp/discord.js` läuft zusätzlich zu `webapp.js` in der Seite, `browser/sperre.js` in allen anderen. Discord schaltet
Sprachkanäle in Handy-Browsern ab, darum meldet sich die App als Tablet. Streams kommen als VP8 oder VP9, weil das eingebaute Chromium
kein H.264 kann; Discord richtet sich danach.

## YouTube und Twitch (0.21.0)

Zwei Apps auf dem Startbildschirm. Sie zeigen die echten Seiten von YouTube und Twitch in der Handy-Ansicht, darum gibt es dort alles,
was die Seiten am Handy können: Videos, Shorts, Livestreams, Suche, Abos, Playlists und Kommentare, bei Twitch Streams mit Chat,
Kategorien, Aufzeichnungen und Clips.

- **Bedienen wie am Handy:** tippen, ziehen zum Rollen, Doppeltipp zum Spulen. Das Mausrad rollt die Seite, bei Shorts wischt es zum
  nächsten Video. Leertaste hält an, Pfeil links und rechts spulen 10 Sekunden. Rechtsklick geht auf der Seite zurück, am Anfang
  zurück zum Startbildschirm.
- **Anmelden:** auf der Seite des Anbieters, also bei Google oder Twitch. Text aus der Zwischenablage (Passwort-Manager) lässt sich mit
  Strg+V einfügen. Die Mod sieht und speichert kein Passwort, man bleibt auch nach einem Neustart angemeldet. Google lehnt
  Anmeldungen in eingebauten Browsern manchmal ab, daran kann die Mod nichts ändern.
- **Vollbild:** Tippt man im Video auf Vollbild, dreht sich das Handy auf die lange Seite und schwebt frei, ohne Arm. **Ziehen**
  verschiebt es über den ganzen Bildschirm, das **Mausrad** ändert die Größe, auf der Zeitleiste spult Ziehen. Platz und Größe bleiben
  gespeichert. Lässt man die Bedien-Taste los, spielt man normal weiter und schaut nebenbei. Videos im Hochformat bleiben hochkant.
- **Kleines Fenster:** Steckt man das Handy weg oder wechselt zum Startbildschirm, läuft das Video klein weiter. Mit der Bedien-Taste
  (linkes Alt, auch bei geschlossenem Handy), im Inventar und im Chat lässt es sich verschieben, mit dem Mausrad vergrößern, anhalten,
  schließen oder zurück ins Handy holen. Stumme Vorschauen in Listen öffnen kein Fenster.
- **Minecraft wird leiser**, solange ein Video mit Ton läuft, auch bei TikTok. Die Lautstärke-Einstellungen von Minecraft bleiben, wie
  sie sind.
- **Menü (drei Punkte unten):** zurück, neu laden, Startseite, Handy drehen, Lautstärke der Videos, Schalter für „Minecraft leiser“
  und „Kleines Fenster“, dazu die **PC-Ansicht** für alles, was es in der Handy-Ansicht nicht gibt. Dafür liegt das Handy quer; am
  Rand oder unten angefasst lässt es sich verschieben.
- Fremde Links öffnen sich im Browser des Handys. Bei einem Anruf oder in einer anderen Video-App hält das Video an. Nach zehn Minuten
  Pause wird die Seite geschlossen; in der App-Übersicht weggewischt endet sie sofort.
- **Beim allerersten Mal** lädt die Mod einmalig Chromium und den Video-Umwandler, wenn sie noch fehlen.

Technik: `webapp` öffnet je App einen Chromium-Tab in Handy-Ansicht (Touchscreen, 360 Seiten-Pixel breit, dunkles Aussehen) und
schickt Mausbewegungen als echte Berührungen. Die Auflösung passt sich der Größe auf dem Monitor an, so bleibt Schrift scharf.
Livestreams kommen als H.264/AAC, was das eingebaute Chromium nicht kann: `browser/MedienStrom` wandelt sie Stück für Stück mit
ffmpeg in VP8/Opus um, während sie laufen. Normale YouTube-Videos brauchen das nicht. Davon hat auch der Browser etwas: Streams und
Mediatheken laufen dort jetzt ebenfalls. Kopiergeschützte Videos (etwa bei Netflix) lassen sich so nicht umwandeln.

## TikTok (0.20.0)

- **Eigene App** auf dem Startbildschirm: das Video im Vollbild, unten Start, Entdecken, Hochladen, Postfach und Profil, oben
  „Folge ich“, „Für dich“ und die Lupe. Sie führt zu Entdecken, dort steht oben eine Suchleiste, und man kann gleich lostippen.
- **Bedienen:** hoch- oder runterwischen (oder Mausrad, Pfeiltasten) wechselt das Video, einmal tippen oder die Leertaste hält es
  an, zweimal tippen gibt ein Herz. Herz, Kommentare, Merken und Teilen liegen rechts am Video.
- **Anmelden:** unten auf „Profil“ tippen. Am schnellsten geht „QR-Code nutzen“ mit der TikTok-App auf dem echten Handy, das klappt
  mit jedem Konto. Telefon, E-Mail und Nutzername gehen auch. Google, Facebook und Apple brauchen ein eigenes Fenster, das es im
  Handy nicht gibt; diese Knöpfe sind ausgeblendet. Die Anmeldung läuft auf der Seite von TikTok, die Mod sieht und speichert kein
  Passwort. Man bleibt angemeldet, auch nach einem Neustart.
- **Ohne Konto** zeigt TikTok nach wenigen Sekunden sein Anmeldefenster.
- **Schnell:** Die nächsten drei Videos werden im Voraus vorbereitet. Verlässt man die App, hält das Video an und geht beim
  Zurückkommen an derselben Stelle weiter.
- **Kein Warten beim Öffnen (0.21.1):** Wer in den letzten 14 Tagen eine App mit Webseite benutzt hat, bei dem startet Chromium kurz
  nach dem Betreten der Welt im Hintergrund. Wer TikTok in den letzten 7 Tagen offen hatte, bei dem lädt es, sobald das Handy in der
  Hand ist: angehalten und stumm. Öffnet man es zweimal hintereinander nicht, hört das bis zum nächsten Öffnen auf.
- **Beim allerersten Mal** lädt die Mod einmalig Chromium (falls der Browser noch nie offen war) und einen kleinen Video-Umwandler
  (rund 26 MB).

Technik: `tiktok` zeigt die normale TikTok-Seite in eigenem Aufbau. Videos laufen durch `browser/VideoUmwandler`: Download, ffmpeg
und Anzeige gleichzeitig statt nacheinander. Davon hat auch der Browser etwas: Videos starten dort früher, Spulen geht, und
Seiten mit strengen Freigaben (wie TikTok) spielen ihre Videos ab. Steht das Bild, obwohl der Ton läuft, setzt die App von selbst neu
an und schreibt eine Zeile „Der Ton läuft, das Bild steht“ ins Log.

## Apps aus anderen Mods (0.19.0)

- **Addon-Apps:** Hängt sich eine andere Mod an die HandyMod, liegt ihre App von selbst auf dem Startbildschirm. Ohne die andere Mod
  ist sie weg. Im AppStore stehen diese Apps unter „Addons“, dort lassen sie sich auch entfernen.
- **Startseite der App:** Suche, Knöpfe, Profil, Favoriten, eingeschaltete Module, Kategorien und weitere Seiten.
- **Modul:** Schalter, Taste, Favorit, was es gerade macht, und alle Einstellungen. Zahlen gehen per Regler oder genau: auf die Zahl
  tippen und eingeben. Lange Listen (Blöcke, Items, Kreaturen) haben eine Suche und Bilder, Farben eine eigene Seite.
- **Taste belegen:** auf „Taste“ tippen und drücken. Kombinationen und Maus-Seitentasten gehen auch, Entf löscht, Esc bricht ab.
- **Erklärung:** Maus kurz auf einer Zeile stehen lassen.
- **Handy-Suche:** Die Lupe auf dem Startbildschirm findet auch Module aus Addon-Apps.

Technik: `api` (Schnittstelle), `addons` (Laden und Seiten). So bindet man eine Mod an: [ADDONS.md](ADDONS.md).

## Bildschirm teilen und Datenbremse (0.18.0)

- **Bildschirm teilen:** Im Videoanruf auf „Teilen“ tippen und bestätigen. Dein Freund sieht dann genau, was du siehst, auch
  Inventar, Chat und Handy. Oben links steht so lange „Dein Bildschirm wird geteilt“, und der Sperrbildschirm hat einen
  Stopp-Knopf. Im Hauptmenü und in der Serverliste geht kein Bild raus.
- **Zuschauen:** Der geteilte Bildschirm ist im Handy zu sehen und mit „Groß im Spiel zeigen“ auch groß daneben. Ist das Handy
  zu, bleibt er klein in der Ecke, und du kannst dabei weiterspielen. Fängt ein Freund an zu teilen, während dein Handy zu ist,
  kommt eine Mitteilung.
- **Aus einem Sprachanruf heraus:** Kamera und Bildschirm lassen sich jetzt dazuschalten (beide brauchen 0.18).
- **Gruppenanrufe** können es auch. Mit HandyMod 0.17 sieht man einen geteilten Bildschirm ebenfalls, aber an den Seiten beschnitten.
- **Datenbremse:** Der Messenger-Server darf im Monat nur eine bestimmte Menge verschicken; wäre sie weg, stünde auch der Chat
  still. Ab der Hälfte wird das Bild in Anrufen über den Server kleiner, ab 85 % geht dort nur noch Ton. Direkte Anrufe betrifft
  das nicht. Der Stand steht unter Messenger → Einstellungen → Anrufe.
- **Weniger Daten:** Schaut gerade niemand hin (Handy zu), kommt nur ein kleines Bild. Beim Öffnen ist es gleich wieder scharf.
- **Protokoll kopieren:** In der Anrufliste und unter dem Qualitäts-Schild. Es zeigt, warum ein Anruf ruckelte oder nicht direkt
  lief, ohne Namen und IP-Adressen.

- **Shader:** Kameras, Arm und Videoanruf sind jetzt mit Iris und Sodium geprüft. Bei sehr wenigen Bildern pro Sekunde blieb der
  Sucher schwarz („Kamera startet …“); das ist behoben.

Technik: `kamera/AnrufKamera` (Aufnahme am Ende jedes Bildes), `messenger/SchirmGross`, `messenger/AnrufProtokoll`, im Relay
`Datenzaehler`. Entwurf in `docs/superpowers/specs/2026-12-22-0.18-bildschirm-daten-design.md`.

## Bessere Anrufe (0.17.0)

- **Videoanrufe bis 720×1280 mit 60 Bildern pro Sekunde** (vorher 270×480 mit höchstens 15). Statt einzelner JPEGs überträgt ein
  eigener Video-Codec nur noch, was sich ändert.
- **Direkte Verbindung:** Anrufe mit Freunden laufen verschlüsselt von PC zu PC (UDP). Klappt das nicht, übernimmt automatisch der
  Messenger-Server, auch mitten im Gespräch. Der Freund kann technisch deine IP-Adresse sehen; abschalten unter Messenger →
  Einstellungen → „Direkte Verbindung“. Wer nicht dein Freund ist (Gruppenanruf), läuft immer über den Server.
- **Passt sich an:** Bildgröße, Bilder pro Sekunde und Datenrate richten sich nach Internet, PC und danach, wie groß das Bild beim
  anderen zu sehen ist. „Auto“ hält das Bild flüssig, „Scharf“ nimmt mehr Pixel, „Sparen“ wenig Daten.
- **Ton** in voller Klangqualität (Opus, 48 kHz) mit weniger Verzögerung; einzelne verlorene Pakete hört man nicht.
- **Handy zu, Kamera läuft:** Der andere sieht dich weiter. Ausschalten mit dem Kamera-Knopf im Anruf.
- **Qualitätsanzeige** unter dem Namen, z. B. „HD · 60 fps“; antippen zeigt Einzelheiten.
- Hat der andere noch eine ältere HandyMod, läuft der Anruf wie bisher. Der Relay muss mindestens 0.17 sein.

Technik: `messenger/film` (Codec), `messenger/leitung` (Verbindung, Datenrate, Tonpuffer), `kamera/AnrufKamera` (Aufnahme auf der
Grafikkarte), Entwurf in `docs/superpowers/specs/2026-12-22-0.17-anrufe-design.md`.

## Dein Arm hält das Handy (0.16.0)

Überall, wo du dich selbst siehst, hält jetzt dein eigener Arm das Handy.

- **Selfie** (Kamera, Messenger, Pixelgram): Die Kamera sitzt da, wo die Hand das Handy hält – etwas seitlich und über den Augen. Der Arm streckt sich mit Ärmel und Rüstung zu ihr, der Kopf schaut in die Linse. Das gespeicherte Foto sieht genauso aus.
- **Winkel ändern:** Beim Bedienen mit gedrückter Maustaste im Sucher ziehen. Beim nächsten Öffnen der Kamera ist der Winkel wieder normal.
- **Videoanruf und Gruppenanruf:** dasselbe Bild, also sehen dich auch die anderen mit Arm. Sie brauchen dafür kein Update.
- **F5-Ansicht:** Bei offenem Handy hält deine Figur ein kleines Handy, auf dem der echte Bildschirm zu sehen ist. Das siehst nur du; andere Spieler sehen deine Figur wie immer.
- Welcher Arm: der auf der Seite, auf der das Handy liegt (Einstellungen → Hand; bei „Mitte“ der linke).

Technik: `kamera/SelbstArm` und `SelfiePose` rechnen die Armhaltung aus der Lage der Figur vor der Kamera aus, deshalb stimmt sie auch beim Schleichen und bei jeder Blickrichtung. `hand/HandyInHand` zeichnet das kleine Handy.

## Messenger, Suche und neue Spiele (0.15.0)
**Messenger**
- **Nachricht antippen** öffnet ein Menü: sechs Reaktionen, Antworten (mit Zitat), Kopieren, Löschen. Eigene Nachrichten
  verschwinden bei allen, fremde nur bei dir. Fotos, Standorte und Spiele haben dafür ein „⋯“.
- **„+“ neben dem Textfeld:** Standort senden, **4 gewinnt** und **Tic-Tac-Toe** gegen Freunde. Man muss nicht gleichzeitig
  online sein – wer dran ist, bekommt eine Mitteilung.
- **Anrufliste** (Hörer in der Chatliste) mit verpassten Anrufen; Anrufe stehen auch im Chat, mit Dauer.
- Uhrzeit und Datum im Chat, Gruppen umbenennen, rollbare Empfängerliste.
- **Sichere Zustellung:** „Zugestellt“ steht erst da, wenn das andere Handy die Nachricht wirklich hat. Bricht die
  Verbindung vorher ab, kommt sie beim nächsten Verbinden. Klappt es gar nicht, steht „Nicht gesendet“ mit Grund dabei.

**Handy**
- **Suche:** Lupe unten auf dem Startbildschirm. Findet Apps (auch im AppStore), Freunde, Gruppen, Notizen, Wegpunkte und
  Rezepte, und rechnet (`3*64+5`). Enter öffnet den ersten Treffer.
- **AppStore** mit Suchfeld und Kategorien, dazu „Was ist neu“ nach jedem Update.
- **Pfeil zum Ziel:** Ist auf der Karte ein Ziel gesetzt, zeigt ein kleiner Pfeil im Spiel Richtung und Entfernung, auch wenn
  das Handy zu ist (Karte → Wegpunkte → „Pfeil im Spiel“: Oben, Über der Hotbar, Aus). Wer ankommt, bekommt eine Mitteilung.
- **Wegpunkte an Freunde senden.** Antippen im Chat setzt sie als Ziel.
- **Snake** und **2048**, nach dem Update einmal von selbst installiert.
- **Mitteilungen pro App stumm schalten:** Einstellungen → Mitteilungen.

**Behobene Fehler (Auswahl)**
- Spiele im Handy bekamen keine Tasten (Leertaste bei Flatterhuhn, Pfeile bei Block Blast, F bei Minesweeper).
- Mob-Radar zeigte links und rechts vertauscht.
- Nachrichten konnten bei einem Verbindungsabbruch verloren gehen und standen trotzdem auf „Zugestellt“.
- „Nicht stören“ hielt die Pop-ups oben rechts nicht zurück; die Mitteilungsliste ließ sich nicht rollen.
- Das Mikrofon einer Sprachnachricht lief weiter, wenn man den Chat verließ.
- Auto-Update sucht jetzt auch während des Spielens und beachtet „aus“, wenn schon ein Update bereitliegt.
- Todes-App setzte bei mehreren Toden das falsche Ziel; Fuchs-Anzeige blieb nach dem Entfernen der App stehen.

Braucht den Relay **ab 0.15** (Protokoll 7). Mit einem älteren Relay läuft der Messenger wie bisher.

## Zoom und getrennte Kameras (0.14.2)
- **Zoom** in der Messenger-, der Pixelgram- und der Kamera-App: 1×, 2×, 4×, 8× antippen oder stufenlos mit dem **Mausrad**
  (Selfie bis 3×). Das Bild wird wirklich näher gerendert und bleibt scharf; der normale Bildschirm zoomt nicht mit.
- Die Messenger-Kamera landet nicht mehr bei „Neuer Beitrag“, nachdem man die Pixelgram-Kamera offen hatte.

## Pixelgram wird von selbst installiert (0.14.1)
Nach dem Update ist Pixelgram einmal automatisch installiert und liegt auf dem Startbildschirm – man muss es nicht erst
im AppStore suchen. Wer es entfernt, bekommt es nicht wieder.

## Pixelgram – Instagram im Handy (0.14.0)
Neue App im AppStore (Kategorie „Freunde“). Beiträge sieht **jeder**, der mit demselben HandyMod-Server
verbunden ist – nicht nur Freunde.
- **Posten:** oben rechts oder unten auf **+** → Snap-Kamera (mit Filtern, Stickern, Text) → **Weiter ➤** →
  Bildunterschrift → **Teilen**. Aus der Galerie oder einem fertigen Snap geht es über „Senden an …“ → **Als Pixelgram-Post**.
- **Feed:** neueste Beiträge zuerst, beim Runterscrollen werden ältere nachgeladen. **Herz** oder **Doppelklick aufs Foto**
  = „Gefällt mir“, Sprechblase = Kommentare. Nochmal auf das Haus tippen lädt neu.
- **Profil:** Bitmoji, Anzahl Beiträge und Likes, **Beschreibung** (eigene über „Profil bearbeiten“, max. 150 Zeichen)
  und Raster aller Beiträge. Auf einen Namen tippen öffnet das Profil.
- **Löschen und Melden:** über „⋯“ am Beitrag. Eigene Kommentare und Kommentare unter eigenen Beiträgen lassen sich
  mit × löschen. Melden drei verschiedene Spieler einen Beitrag, wird er für alle ausgeblendet.
- **Mitteilung**, wenn jemand deinen Beitrag liked oder kommentiert.
- Braucht den Relay **ab 0.14** (Protokoll 6). Damit Beiträge einen Neustart bei Render überleben, speichert der Relay sie in
  **Supabase** – Einrichtung in `relay/ANLEITUNG.md` (SQL-Datei ausführen, zwei Umgebungsvariablen bei Render).

## Flammen wie bei Snapchat (0.13.2)
- Schickt ihr euch an einem Tag **beide** mindestens einen **Snap** (Foto – Text und Sprachnachrichten zählen nicht),
  zählt der Tag. Ab **3 Tagen** am Stück steht hinter dem Namen die Flamme mit Zahl, z. B. „Max 12🔥“.
- Zu sehen in der Chatliste, im Chat oben, bei „Senden an …“ und unter „Meine Freunde“.
- Ein Tag geht bis **Mitternacht deutscher Zeit** – für alle gleich, damit beide dieselbe Zahl sehen.
- Fehlt heute noch ein Snap und sind es weniger als 4 Stunden bis Mitternacht, erscheint die **Sanduhr** ⌛, im Chat steht,
  wer noch snappen muss, und es kommt einmal eine Mitteilung „Flamme mit … erlischt bald“ (Tippen öffnet die Kamera für ihn).
- Vergeht ein ganzer Tag ohne Snaps von euch beiden, ist die Flamme weg. Gruppen haben keine Flammen.
- Snaps von vor dem Update werden einmalig mitgezählt.

## Snap bearbeiten und verschicken wie bei Snapchat (0.13.1)
- Die Kamera zeigt vor dem Foto nur noch Filter, Kamera drehen und (bei Selfies) Zubehör.
- Nach dem Auslösen öffnet sich **Bearbeiten**: rechts **T** (Text), **☺** (Sticker), **⌚** (Uhrzeit/Koordinaten), **↶** (letztes/ausgewähltes weg).
- Jedes Element lässt sich antippen, **verschieben** (ziehen), **größer/kleiner** machen (Griff unten rechts ziehen oder Mausrad)
  und **löschen**: × am Element, auf den Mülleimer ziehen, ↶ oder Entf. Text nochmal antippen = Text ändern.
- „Speichern“ legt das fertige Bild in der Galerie ab, × verwirft das Foto.
- Nach „Senden“ geht es sofort zurück zur Chatliste (oder in den Chat, aus dem man kam). Unten dreht sich ein Kreisel
  „Snap wird gesendet …“, bis der Server ihn bestätigt, dann „Snap gesendet ✓“. Der Snap landet zusätzlich in der Galerie.

## Gruppenanrufe, Bildtausch und Audio-Einstellungen (0.13.0)
**Gruppenanrufe** (wie WhatsApp, Snapchat und Discord): Im Gruppenchat oben auf Telefon oder Kamera tippen.
- Alle anderen Mitglieder klingeln (auch als Pop-up oben rechts, wenn das Handy zu ist). Bis zu 8 Leute.
- Kacheln für alle: Kamerabild oder Kopf, **grüner Rand beim Sprechen**, rotes Mikro-Symbol bei Stumm.
  Eine Kachel antippen holt sie groß (die anderen klein darunter), nochmal antippen zurück zum Raster.
- Unten: Stumm, Kamera an/aus, Kamera drehen, Auflegen. Bei vielen Leuten werden die Bilder automatisch kleiner.
- Wer auflegt, kann im Gruppenchat über **„Beitreten“** jederzeit wieder rein; der Anruf endet, wenn alle weg sind.
- Grüne Pille, Sperrbildschirm und Mitteilungszentrale führen auch zum Gruppenanruf zurück.
- Braucht den aktuellen Messenger-Server (Protokoll 5).

**Videoanruf (FaceTime):** Das kleine Bild oben rechts antippen tauscht groß und klein – nochmal tippen tauscht zurück.

**Handy-Einstellungen › Audio & Mikrofon:**
- Mikrofon und Ausgabe (Lautsprecher/Kopfhörer) auswählen; „Standard (System)“ nimmt das Gerät von Windows.
- Mikrofon-Lautstärke 0–200 % mit „Mikrofon testen“ (Pegelbalken).
- Lautstärke jedes Spielers einzeln (0–200 %) – gilt in Anrufen, Gruppenanrufen und bei Sprachnachrichten, nur bei dir.

## Kontakte, Gruppen und Nachrichten bleiben (0.12.0)
Der kostenlose Messenger-Server bei Render verliert bei jedem Neustart seine Daten – und neu gestartet wurde er bei jedem
Mod-Update (und nach längerer Pause). Darum waren Kontakte und Gruppen weg, und mit ihnen verschwanden die Chats aus der Liste.
- **Das Handy merkt sich jetzt Kontakte und Gruppen selbst** (neben den Nachrichten, die schon immer auf deinem PC lagen).
  Sie stehen sofort in der Chat-Liste, auch bevor der Server antwortet.
- **Merkt das Handy, dass der Server frisch ohne Daten ist**, schickt es seine Kopie. Eine Freundschaft kommt zurück, sobald
  **beide** Seiten sie gemeldet haben – bis dahin steht beim Kontakt „Kommt zurück, sobald … online ist“. Gruppen bekommen ihre
  alte Id zurück; wer laut Kopie Mitglied war, wird beim nächsten Online-Sein wieder aufgenommen. Fremde können sich so weder
  als Freund eintragen noch in Gruppen einschleichen.
- **Der Server startet nicht mehr bei jedem Mod-Update neu**, nur noch, wenn sich der Server-Code selbst ändert.
- Was nicht geht: Nachrichten, die gerade auf dem Server auf einen Offline-Freund warteten, sind bei einem Neustart weg
  (die eigenen bleiben bei dir als „Wird gesendet“ stehen). Storys sind ebenfalls weg.

## Zurück zum Anruf (0.11.3)
Wer während eines Anrufs (auch FaceTime) die Anruf-Ansicht verlässt, kommt jetzt immer wieder genau dorthin zurück, wo er war –
samt der Seiten darunter (z. B. Messenger › Anruf, „Zurück“ funktioniert wie vorher):
- **Grüne Pille oben links** mit der Anrufdauer antippen (vorher öffnete das Antippen die Mitteilungszentrale).
- **Sperrbildschirm:** oben steht eine grüne Karte „Max · Anruf · 0:42“ – antippen.
- **Mitteilungszentrale:** dieselbe Karte ganz oben – antippen.

## Server-Info: Wer ist online? (0.11.2)
In der Server-Info gibt es das aufklappbare Menü „Wer ist online?“: Antippen zeigt alle Spieler auf dem Server mit Kopf,
Ping (farbig) und Spielmodus (Kreativ, Abenteuer, Zuschauer); du stehst oben. Ab 9 Spielern erscheint ein Suchfeld.
Die Liste ist dieselbe, die der Server für die Tab-Liste schickt – Server, die Spieler dort verstecken, zeigen sie auch hier nicht.

### Koordinaten (0.23.0)
Unter jedem Namen steht, wo der Spieler ist, dazu Entfernung, Himmelsrichtung und ein Pfeil, der sich mit deinem Blick dreht.
Wie genau das ist, bestimmt der Server, denn kein Client erfährt mehr, als er geschickt bekommt:

| Wo ist der Spieler? | Anzeige |
|---|---|
| Du siehst ihn, oder sein Chunk liegt in deiner Sichtweite | `1204, 64, -388` · `21 m NO` |
| Weiter weg, bis etwa 330 Blöcke | `≈ 1208, ?, -392` · `≈ 294 m W` (auf etwa 16 Blöcke genau, ohne Höhe) |
| Noch weiter weg | `Weit weg` · `S` (nur die Richtung) |
| Andere Dimension, versteckt (schleicht, unsichtbar, Kürbis oder Mob-Kopf auf) oder Ortungsleiste auf dem Server aus | `Position unbekannt` |
| Freund auf demselben Server, der seinen Standort im Messenger teilt | immer genau, bei anderer Dimension mit deren Namen davor |

Die mittleren drei Stufen kommen aus der Ortungsleiste, die Minecraft selbst über der Hotbar zeigt (Spielregel `locator_bar`).
Manche Server verbieten Mods, die Spielerpositionen anzeigen. Im Zweifel vorher in den Regeln nachsehen.

## Fuchs-Zähler (0.11.1)
Deine Mod „Fox Counter“ als App: zählt die lebenden Füchse im Chunk, in dem du stehst (rot und Schnee getrennt).
- **Höhe begrenzen:** von welcher bis zu welcher Höhe gezählt wird – mit − / +, „Hier“ (deine aktuelle Höhe) oder Regler.
  Vertauschte Grenzen werden automatisch geordnet, beide Grenzen zählen mit.
- **Über der Hotbar:** an = „Füchse im Chunk: N“ steht wie bisher über der Hotbar, aus = die Anzahl gibt es nur in der App.
- Die alte `foxcounter-1.0.0.jar` kann aus dem mods-Ordner raus, sonst steht die Anzeige doppelt da.

## Visuals (0.11)
PvP- und Spaß-Effekte im Stil von „Soup Visuals“, komplett neu geschrieben (eigener Code, keine Teile der Original-Mod) und mit
neuem Aufbau wie die iPhone-Einstellungen: Suche oben, Kategorien (Effekte, HUD, Hand & Sicht, Welt, Sounds), in jedem Modul
Schalter, Regler, Auswahl und Farben, dazu „Auf Standard zurücksetzen“. **Alles ist nur auf deinem Bildschirm zu sehen.**

- **Effekte:** Jump Circles (4 Stile, auch bei anderen Spielern), Trails, China Hat (du und Freunde), Target Render (Ring,
  Kristalle, Seelen), Freunde-Ziel, Hit Particles (6 Arten), Ender-Perlen-Spur und Flugbahn-Vorschau (standardmäßig aus, manche
  Server verbieten sie), Totem Pop mit Zähler, Ambient-Partikel. **Neu:** Kill-Effekte (Blitz, Konfetti, Seelen, Feuerwerk),
  Schadenszahlen (Herzen oder Lebenspunkte, Krit-Farbe), Trainings-Dummy (Schläge gehen nicht an den Server).
- **HUD, frei verschiebbar:** „HUD bearbeiten“ öffnet einen Editor: Elemente ziehen, Mausrad = Größe, Rechtsklick = an/aus,
  Ränder und Mitte rasten ein. Watermark, Modulliste, Target HUD (Leben, Abstand, Rüstung, Totems, Siegchance), Rüstung,
  Tränke, Cooldowns, Keystrokes mit CPS, Spieler-Info, Inventar-HUD, Scoreboard und Bossleisten (verschieben, verkleinern).
  **Neu:** Combo-Zähler, Hit-Marker, Low-HP-Warnung. Außerdem eigenes Fadenkreuz, moderne Hotbar, Tab-Liste mit Ping als Zahl.
- **Hand & Sicht:** Hand-Position/-Größe, Schwung-Animation und -Tempo, Blockrahmen, Hitboxen, Kein Feuer, End-Kristall.
- **Welt (neu):** eigene Uhrzeit, eigenes Wetter, Himmel- und Nebelfarbe – nur im Client, der Server merkt nichts.
- **Freunde** (Messenger-Freunde + eigene Liste) bekommen keine Treffer-/Kill-Effekte. **Profile** speichern alle Werte samt
  HUD-Plätzen, **Statistik** zählt Treffer, Krits, Kills, beste Combo, Totems und Sprünge, **Design** legt zwei Themafarben
  oder Regenbogen fest.
- Alles wird mit Tiefentest gezeichnet: nichts ist durch Wände sichtbar (kein ESP).
- Nicht übernommen: der Glas-/Invert-Shader für die Hand (braucht eigene Shader und ist mit dem neuen Render-System von
  1.21.11 nicht zuverlässig machbar).

## App-Übersicht und Startbildschirm-Seiten (0.10)
- **App-Übersicht:** Rechts neben dem Home-Balken sitzt ein kleiner Fenster-Knopf. Er zeigt die zuletzt benutzten Apps als Karten mit Live-Vorschau. Karte antippen = App genau dort weiter, wo du warst; Mausrad oder seitlich ziehen = blättern; ✕ oder Karte nach oben ziehen = App schließen; „Alle schließen“; daneben tippen = Startbildschirm. Gemerkt werden bis zu 8 Apps.
- **Mehrere Startbildschirm-Seiten:** Nach links/rechts ziehen, Mausrad oder die Punkte unten wechseln die Seite. Volle Seiten laufen automatisch auf die nächste über.
- **Apps verschieben:** Lange auf eine App drücken → Bearbeiten. App antippen (sie wird hervorgehoben), dann Ziel antippen: eine andere App (dort einfügen) oder einen freien Platz – auch auf einer anderen Seite (Pfeile am Rand oder Punkte). „+ Seite“ legt eine neue Seite an. Leere Seiten verschwinden nach „Fertig“ von selbst.

## Zähler (0.9.3)
App zum Zählen: Mit „+ Neue Zelle“ legst du beliebig viele Zellen an. Sie stehen untereinander und sind von 1 an
durchnummeriert. Rechts vom Namen steht die Zahl (startet bei 0) mit − und +, mit gedrückter Umschalttaste in
Zehnerschritten. Namen antippen zum Umbenennen – dort gibt es auch „auf 0“ und „Löschen“. Unten steht die Summe.

## Videos im Browser (0.9.2)
Freies Chromium kann kein H.264/AAC – damit liefen z. B. TikTok-Videos nicht. Jetzt wandelt die HandyMod solche Videos
automatisch um: Sie lädt die Videodatei (mit den Cookies der Seite), prüft die Codecs und macht mit **ffmpeg** ein
WebM (VP8 + Opus) daraus, das schon während der Umwandlung abspielt. Fertige Videos bleiben im Zwischenspeicher
(höchstens 600 MB in `config/handymod-erweiterung/browser-videos`), Wiederholen und Spulen gehen dann sofort.

- ffmpeg wird beim ersten Video einmalig heruntergeladen (Windows/Linux, ca. 80–100 MB, LGPL-Build von github.com/BtbN/FFmpeg-Builds, Prüfsumme wird geprüft). Ist ffmpeg schon installiert, wird es benutzt. **macOS:** `brew install ffmpeg`.
- Gilt für Videos, die als Datei geladen werden (TikTok, viele .mp4-Links), seit 0.21.0 auch für solche, die Seiten stückweise nachladen (Livestreams, Mediatheken). YouTube braucht es meist nicht (VP9/AV1).
- Kurzer Hinweis oben im Browser, solange umgewandelt wird.
- Die Fäden, die Videos holen und an Chromium weiterreichen, gehen dem Spiel vor (seit 0.21.1). Sie rechnen kaum, sie warten fast nur
  auf Netz und ffmpeg. Vorher hatten sie weniger Vorrang als das Spiel, und solchen Fäden gibt Windows nichts ab, solange Minecraft alle
  Kerne braucht: Bis zum ersten Bild vergingen dann rund 40 Sekunden, jetzt ungefähr eine.
- Jede Umwandlung rechnet mit einem Faden (seit 0.21.1). Mehrere warten beim VP8-Kodierer unter Volllast aufeinander: Unter Windows
  schaffte ein ausgelasteter PC mit vier Fäden höchstens ein Fünftel der nötigen Geschwindigkeit, mit einem das Anderthalb- bis Vierfache.
- Umgewandelte Videos anderer Fassungen der Mod werden beim Start gelöscht (`FASSUNG` in `VideoUmwandler`).

## Pop-up-Mitteilungen (0.9.1)
Ist das Handy zu, erscheinen neue Mitteilungen (Messenger, Family Link, Wecker …) als Karte **oben rechts im Spiel** – mit App-Symbol, kurzem Ton und Hinweis, mit welcher Taste man das Handy öffnet. Bis zu drei stapeln sich, jede verschwindet nach gut 5 Sekunden. Ein eingehender Anruf bleibt stehen, bis man annimmt oder ablehnt. Bei „Nicht stören“ gibt es keine Pop-ups; Trank-Symbole werden nicht verdeckt.

## FaceTime (0.9)
Videoanrufe im Messenger: im Chat auf das Kamera-Symbol neben dem Telefon tippen.

- Dein Bild ist die **Spielkamera des Handys** (Selfie = dein Minecraft-Charakter von vorn, „Drehen“ = Rückkamera) – keine echte Webcam.
- Videoqualität einstellbar (Messenger → Einstellungen → Videoanrufe): Sparen 180×320/10 B/s, **Normal 270×480/15 B/s**, Hoch 360×640/20 B/s. Nur der benötigte Bildausschnitt wird von der Grafikkarte gelesen und sauber verkleinert; ist die Leitung voll, werden Bilder verworfen statt sich zu stauen (der Ton bleibt flüssig).
- Knöpfe: Stumm, Kamera an/aus, Drehen, Auflegen; eigenes Bild klein oben rechts.
- **Der Relay-Server muss auf 0.9.0 aktualisiert werden** (Protokoll 3). Mit einem älteren Server gehen normale Anrufe weiter, Videoanrufe zeigen einen Hinweis.

## Browser (0.8)
Ein echter Webbrowser auf Chromium-Basis, direkt im Handy – **in der HandyMod-JAR ist alles drin, es ist keine zweite Mod nötig.**

- Adressleiste mit Suche (DuckDuckGo), Zurück/Vor, Neu laden, Lesezeichen (☆), Startseite mit Favoriten und Verlauf.
- Antippen klickt, Ziehen scrollt wie auf dem Handy, Mausrad scrollt. Nach dem Antippen der Seite geht die Tastatur an die Webseite, **Esc** gibt sie wieder frei.
- „Mobil“/„PC“ rechts in der Adressleiste schaltet zwischen Handy- und Desktop-Ansicht.
- Anmeldungen (z. B. TikTok, YouTube) bleiben gespeichert wie in Chrome – im Ordner `config/mcef-modern/cache`. Die HandyMod liest diese Daten nicht.
- **Beim allerersten Öffnen** lädt der Browser einmalig Chromium herunter (einige hundert MB, plattformabhängig). Danach startet er sofort.
- Läuft auf Windows, macOS und Linux (64 Bit), nicht auf Android/Pojav. Manche Virenscanner blockieren Chromium beim ersten Start.
- Bekannte Grenzen: Manche Videos (H.264/AAC) spielen evtl. nicht, weil frei verteiltes Chromium diese Codecs oft nicht enthält. Links, die ein neues Fenster öffnen wollen, öffnen sich evtl. nicht. Google-Anmeldung lehnt eingebettete Browser oft ab.
- Technik: MCEF Modern (LGPL-2.1) ist als Jar-in-Jar eingebettet, siehe `LIZENZEN-DRITTE.md`.
- Seiten zeichnet der Prozessor, nicht die Grafikkarte (seit 0.21.1): Die ist mit Minecraft beschäftigt, und auf sie zu warten kann das
  Bild anhalten. WebGL (Browserspiele) läuft weiter über die Grafikkarte. Umschalten: `"grafikkarte": true` in
  `config/handymod-erweiterung/browser.json`, gilt ab dem nächsten Spielstart.

## Spaß-Apps (0.7)
- **Soundboard:** 20 Minecraft-Geräusche auf Knopfdruck (Ziege, Creeper, Villager, Rülpser …), optional mit lustiger Tonhöhe. Nur du hörst sie.
- **Würfel & Münze:** 1–3 Würfel mit Summe oder Kopf/Zahl, mit Animation.
- **Orakel:** die magische Kugel beantwortet Ja/Nein-Fragen.
- **Haustier:** ein Pixel-Axolotl zum Füttern und Streicheln; Hunger und Laune sinken mit der Zeit, es meldet sich bei Hunger.
- **Keks-Klicker:** Keks antippen, Cursor/Omas/Farmen/Minen/Fabriken kaufen, die weiterbacken.
- **Mob-Radar:** Lebewesen in der Nähe als Radar (feindlich rot, friedlich grün, Spieler blau), oben = Blickrichtung.
- **Schrittzähler:** gelaufene Blöcke heute (nur zu Fuß am Boden), Tagesziel, Wochenverlauf.

## Neue Werkzeuge (0.6)
- **Bauliste:** Projekte mit Items und Mengen; was im Inventar ist, wird automatisch abgehakt (mit Stacks/Shulker-Anzeige).
- **Farm-Rechner:** Ertrag messen (Inventar oder offene Truhe), Zuckerrohr/Kaktus/Bambus/Seetang aus dem Random Tick berechnen, eigene Farm durchrechnen.
- **Todes-App:** speichert jeden Tod mit Ort, zeigt Richtung und Entfernung, Item-Timer (5 Min., läuft nur bei geladenem Bereich), „Als Ziel“ für die Karte.
- **Notizen:** mehrzeiliger Notizblock, Text aus einem Buch in der Hand oder vom angeschauten Schild übernehmen.
- **Server-Info:** Ping, Spieler, TPS-Schätzung mit Verlauf, Online-Zeit.

## Messenger im Snapchat-Stil (neu, ersetzt „Nachrichten“)
Drei Seiten – wischen oder unten antippen: **Chat** links, **Kamera** in der Mitte, **Karte** rechts.
- **Bitmojis** sind die echten Skins der Spieler: Kopf als Profilbild, ganze Figur auf der Karte.
- **Chat:** „Neuer Snap“/„Neuer Chat“, „Zugestellt“, „Geöffnet“, „tippt …“, Snaps als Bild. Der alte /msg-Chat ist unten in der Liste weiter erreichbar.
- **Freunde:** per Name hinzufügen, der andere nimmt an. Family-Link-Personen werden automatisch Freunde, wenn ihr euch gegenseitig in Family Link habt.
- **Storys:** Fotos für alle Freunde, 24 Stunden sichtbar, mit „Gesehen von“.
- **Kamera:** Farbfilter (S/W, Sepia, Warm, Kalt, Neon), Minecraft-Effekte (Unterwasser, Nether-Glut, Nachtsicht, Retro-Pixel), Selfie-Zubehör (Zylinder, Sonnenbrille, Krone), Sticker, Text und Uhrzeit/Koordinaten. Was im Sucher zu sehen ist, steht genau so im Foto. Fotos landen in der eigenen **Galerie** des Messengers.
- **Karte:** Freunde, die ihren Standort teilen, mit Entfernung und Koordinaten. Teilen ist freiwillig und standardmäßig aus; im **Geistmodus** bist du unsichtbar.
- Läuft über den eigenen **HandyMod-Relay** (siehe `relay/ANLEITUNG.md`). Anmeldung über das Minecraft-Konto wie bei einem Server.
- **Alles läuft über den Relay – es werden keine /msg-Nachrichten mehr verschickt**, auch Family Link nicht. Family Link braucht deshalb den Messenger-Server.
- **Gruppenchats:** Gruppe aus Freunden anlegen, Mitglieder hinzufügen, verlassen; Snaps auch an Gruppen.
- **Sprachnachrichten:** Mikrofon-Knopf im Chat, bis 90 Sekunden, mit Wellenform und Abspielen.
- **Sprachanrufe 1:1:** Hörer-Knopf im Chat. Klingeln, Annehmen/Ablehnen, Stumm, Auflegen; grüne Pille oben, solange ein Anruf läuft. Lautstärke = Minecraft „Gesamt“ × „Stimme/Sprache“. Ton: 16 kHz, komprimiert (IMA-ADPCM, ca. 8 KB/s pro Richtung).
- Gruppen, Sprachnachrichten und Anrufe brauchen den Relay ab Version 0.6.

## Spotify (neu)
Zeigt, was die **Spotify-App auf diesem Computer** gerade spielt – in der App „Spotify“, auf dem Sperrbildschirm, in der Mitteilungszentrale und als Widget. Mit Zurück, Pause/Abspielen und Weiter.
- **Linux (z. B. Omarchy):** über MPRIS mit `playerctl` (ersatzweise `dbus-send`) – mit Cover, Album und Fortschritt.
- **Windows:** liest den Fenstertitel der Spotify-App (Titel und Künstler, kein Cover/Fortschritt). Die Knöpfe gehen direkt an das Spotify-Fenster.
- **macOS:** über AppleScript.
- Spotify auf dem echten Handy oder einem anderen Gerät ist von hier aus nicht sichtbar. Es wird nichts an einen Server geschickt; nur das Cover wird von Spotifys Bildserver geladen.

## Mitteilungen wie beim iPhone (neu)
- **Banner:** Kommt eine Mitteilung, gleitet oben im Handy ein Banner herein und verschwindet nach gut 4 Sekunden. Antippen öffnet die App. Bei „Nicht stören“ bleibt es aus.
- **Sperrbildschirm:** Unter der Uhr stehen die Mitteilungen, neueste oben, dazu „Jetzt läuft“ bei Musik. Passen nicht alle hin, sind die restlichen gestapelt („+ N weitere“ öffnet die Mitteilungszentrale).

## Uhr
- **Wecker**: zur Minecraft-Zeit (z. B. „Abend 18:00“ = Sonnenuntergang) oder zur echten Uhrzeit. Klingelt mit Glockenton, Hinweis oben rechts und Mitteilung, auch wenn das Handy zu ist. „Nicht stören“ schaltet den Ton ab. Bei Zeitsprüngen (Schlafen, `/time set`) klingelt er nicht.
- **Stoppuhr** mit Runden, **Timer** mit Schnellwahl (1–30 Min.) und ±-Knöpfen.
- Gespeichert in `uhr.json`.

## Widgets (neu)
Oben auf dem Startbildschirm: links Spielzeit, Tagesabschnitt und Wetter, rechts je nach Lage Musik (mit Play/Pause), das aktuelle Kartenziel mit Entfernung und Pfeil oder Timer/nächster Wecker. Antippen öffnet die App. Im Bearbeiten-Modus mit dem Minus ausblenden, mit „+ Widgets“ wieder einblenden.

## Apps umsortieren (neu)
Lange drücken → Bearbeiten-Modus. Eine App antippen (sie wird hervorgehoben), dann die Zielstelle antippen – die App rückt dorthin. Die Reihenfolge steht in `startseite.json`; neu installierte Apps kommen ans Ende.

## Apps entfernen

- Wie beim iPhone: auf dem Startbildschirm ein App-Symbol **lang gedrückt halten** (Maustaste halten) → die Symbole wackeln, entfernbare Apps bekommen ein **−**. Antippen → „App entfernen?“ → **Entfernen**. Oben rechts **Fertig** beendet den Modus.
- Alternativ im AppStore auf der Seite der App: „App deinstallieren“.
- Systemapps (Nachrichten, Kamera, Fotos, Einstellungen, AppStore) bleiben. Daten der App bleiben gespeichert; im AppStore lässt sie sich jederzeit wieder laden.

## Musik (neu)

- Alle Schallplatten-Lieder des Spiels (21) als Bibliothek mit Cover, Künstler und Länge; „Jetzt läuft“ mit drehender Platte, Fortschritt, Zurück/Pause/Weiter, Zufall, Wiederholen und Lautstärke (Regler „Plattenspieler“).
- Spielt nur auf deinem Client. Solange Musik läuft, pausiert die normale Hintergrundmusik.

## Mitteilungszentrale & Kontrollzentrum (neu)

- Tippen auf die Statusleiste links/Mitte öffnet die **Mitteilungszentrale**: Datum, große Uhr, „Jetzt läuft“, alle Mitteilungen (Nachrichten, Family Link) mit App-Symbol und Zeit; Tippen öffnet die App, × entfernt, „Alle löschen“. Roter Punkt in der Statusleiste = Ungelesenes.
- Tippen oben rechts öffnet das **Kontrollzentrum**: Musik-Kachel, Taschenlampe, Nicht stören, Kamera, Rechner und Lautstärke.
- Sperrbildschirm: unten links Taschenlampe, unten rechts Kamera.

## Taschenlampe (neu)

- Lichtkegel in Blickrichtung (bis 20 Blöcke, Licht-Level bis 14), wie „dynamisches Licht“: nur auf deinem Bildschirm, beleuchtet nur Sichtbares, kein Blick durch Wände. Gelber Punkt in der Statusleiste, solange sie an ist.
- Grenze: Mobs und Spieler werden davon nicht heller (nur Blöcke).

## Kamera (neu)

- **Live-Sucher:** Der Handybildschirm zeigt live, was in der Bildmitte am Fadenkreuz ist – ohne Handy, Hotbar oder andere Anzeigen. Zoom 1×, 2×, 4×.
- **Foto:** Auslöser (oder die Foto-Taste) speichert genau diesen Ausschnitt als PNG in `config/handymod/fotos/`, die Fotos-App zeigt es an.
- **Selfie:** Der Dreh-Knopf schaltet auf die Frontkamera. Dafür zeigt Minecraft jedes dritte Bild kurz die Welt aus einer Kamera eine Armlänge vor deinem Gesicht; dieses Bild landet im Sucher (gespiegelt wie bei echten Handys, das gespeicherte Foto nicht gespiegelt). Auf dem Bildschirm bleibt deine normale Sicht stehen. Kosten: Solange der Selfie-Modus offen ist, zeigt die Welt etwa ein Drittel weniger Bilder pro Sekunde.

## Karte & Wegpunkte

- Minikarte von oben (48 × 48 Punkte) aus den Chunks, die der Client geladen hat – Farben wie auf einer Minecraft-Karte, mit Höhenschattierung. Zoom 1/2/4/8 Blöcke pro Punkt (Mausrad oder −/+). Im Nether wird unter der Decke gesucht.
- Koordinaten, Blickrichtung und die passende Nether-/Oberwelt-Position (÷8 / ×8).
- Wegpunkte mit Name und Farbe, eines davon als Ziel mit Richtungspfeil und Entfernung. Gespeichert in `wegpunkte.json`, getrennt nach Einzelspielerwelt bzw. Serveradresse.
- Grenze: Was nicht geladen ist, kann die Karte nicht zeigen (schwarz).

## Rezepte

- Liest das Rezeptbuch des Spielers: Werkbank (geformt/formlos), Ofen und Steinsäge. Der Server schickt nur freigeschaltete Rezepte – genau die zeigt die App, mit Hinweis.
- Suche nach Name (Spielsprache) oder Item-ID, Gitteransicht mit wechselnden Alternativen (z. B. alle Holzarten), grüner Punkt = jetzt herstellbar.
- Mengenrechner: 1 bis 512 Stück → wie oft herstellen und wie viele Zutaten (in Stacks).

## Wetter & Zeit

- Uhrzeit (Tick 0 = 6:00), Tag, Tagesabschnitt, Wetter (klar/Regen/Gewitter), Zeit bis Sonnenauf- bzw. -untergang, ob man schlafen kann, ob Monster im Freien spawnen, Mondphase, echte Uhrzeit.
- Keine Wettervorhersage: Die Restdauer des Wetters schickt der Server dem Client nicht.

## Rechner

- Punkt vor Strich, Klammern (automatisch geschlossen), Prozent, ±, Komma, Tausenderpunkte, Weiterrechnen mit dem Ergebnis, „Fehler“ bei Division durch 0. Tastatur: Ziffern, + − * /, Enter, Rücktaste, Entf.
- Große ganze Zahlen zusätzlich als Stacks (64), Shulkerkisten (1 728) und Doppeltruhen (3 456).

## Block Blast

- 8×8-Feld, immer drei Teile zur Auswahl (Linien, Quadrate, L, T, S, Ecken … in allen Drehungen). Teile lassen sich nicht drehen.
- **Bedienung:** Teil unten antippen, dann aufs Feld tippen. Die Vorschau zeigt, wo das Teil landet, und lässt Reihen aufleuchten, die verschwinden würden. Ungültige Stellen werden rot. Tastatur: `1`–`3` wählen, Pfeiltasten bewegen, `Enter`/`Leertaste` setzen.
- Volle Reihen und Spalten verschwinden gleichzeitig, mit Animation.
- **Punkte:** 1 pro Block. Für L geleerte Linien gibt es 10·L·L, mal Combo. Die Combo steigt mit jedem Zug, der etwas leert, und verfällt nach drei Zügen ohne Leeren. Ein komplett leeres Feld bringt +300.
- Neue drei Teile kommen, wenn alle gesetzt sind. Es wird so gezogen, dass mindestens eines passt.
- Passt nichts mehr: „Keine Züge mehr“ oder „Neuer Rekord!“ und „Nochmal“.
- Spielstand und Rekord werden nach jedem Zug gespeichert. Man kann das Handy zumachen und später weiterspielen.

## Flatterhuhn

- Tippen (oder Leertaste/Pfeil hoch) lässt das Huhn flattern. Es fliegt durch Lücken zwischen bemoosten Steinsäulen.
- Jede geschaffte Säule gibt einen Punkt. Boden oder Säule beenden den Flug, danach „Nochmal“.
- Die Physik läuft in festen Schritten (1/120 s), damit sie bei jeder Bildrate gleich ist. Rekord in `spiele.json`.

## Memory

- 16, 20 oder 24 Karten (Leicht, Mittel, Schwer). Die Motive sind echte Minecraft-Gegenstände wie Diamant, Kuchen, TNT oder Bogen, gezeichnet mit dem Item-Renderer des Spiels.
- Karten drehen sich animiert um. Falsche Paare bleiben kurz offen, ein dritter Tipp dreht sie sofort zurück.
- Züge, Zeit und die wenigsten Züge pro Stufe werden gespeichert.

## Minesweeper

- Leicht 8×8 mit 10 Minen, Mittel 10×12 mit 20, Schwer 10×14 mit 32.
- „Graben“ und „Fahne“ zum Umschalten (Taste `F`). Der erste Tipp ist immer sicher und öffnet eine Fläche.
- Tippen auf eine Zahl, um die alle Fahnen stehen, deckt die restlichen Nachbarn auf.
- Bestzeit pro Stufe.

## Handy in der Hand (3D)

- Das Handy liegt räumlich in der Hand: echte Perspektive (zur Bildmitte gedreht, oben leicht nach hinten gekippt), mit sichtbarer Gehäusekante. Dafür wird es zuerst flach in ein eigenes Bild gezeichnet und dann als 3D-Fläche angezeigt – Listen und Apps bleiben sauber zugeschnitten.
- Es bewegt sich: beim Umsehen hängt es kurz hinterher und schwingt zurück, beim Laufen wippt es, im Stand „atmet“ es leicht.
- Gehalten von einem echten Block-Arm in 3D (4×12×4 Skin-Pixel mit Ärmel-Schicht, auch Alex-Arme), in derselben Perspektive wie das Handy. Links/Mitte = linke Hand, rechts = rechte Hand. Die haltende Hand zeigt solange kein Item (z. B. Totem in der Zweithand).
- **Im Inventar** (auch Truhen, Werkbank, Öfen …): Ist das Handy offen, steht es flach neben dem Inventar und lässt sich mit der Maus bedienen (Linksklick tippen, Rechtsklick zurück, Mausrad scrollen, Schreiben). Die Handy-Taste öffnet und schließt es auch dort.
- Beim Bedienen dreht es sich flach zum Spieler und wird direkt gezeichnet – jede Tippfläche stimmt genau.
- Ein-/ausschalten: `/handyhand`, `/handyhand an`, `/handyhand aus` (gespeichert in `hand.json`).

## Startbildschirm

- Bei vielen Apps lässt sich der Startbildschirm mit dem Mausrad scrollen (auch im Inventar). Rechts zeigt ein Balken die Position, unten/oben blättert ein kleiner Pfeil eine Seite weiter.
