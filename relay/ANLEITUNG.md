# HandyMod-Relay einrichten

Der Relay-Server verbindet die Handys: Chat, Snaps, Storys und geteilte Standorte. Er läuft **unabhängig vom
Minecraft-Server** – ihr könnt also auf jedem Server (auch auf fremden) chatten. Nötig ist nur **Java 21 oder neuer**.

## 1. Starten

Die Datei `handymod-relay-<version>.jar` hängt an jedem GitHub-Release.

| Wo | So geht's |
|---|---|
| **Windows-PC** | JAR und `start-relay.bat` in einen Ordner legen, Doppelklick auf `start-relay.bat`. |
| **Omarchy / Linux** | `./start-relay.sh` oder als Dienst: siehe `handymod-relay.service`. |
| **VPS mit Docker** | JAR neben das `Dockerfile` legen, dann `docker build -t handymod-relay .` und `docker run -d -p 25580:25580 -v handymod-relay:/daten --restart unless-stopped handymod-relay` |

Danach im Browser `http://<adresse>:25580` öffnen – dort muss „HandyMod-Relay läuft“ stehen.

## 2. Von außen erreichbar machen

- **VPS:** Port 25580 (TCP) in der Firewall freigeben, z. B. `sudo ufw allow 25580/tcp`.
- **Zuhause:** Im Router eine Portfreigabe TCP 25580 auf deinen PC einrichten. Freunde brauchen deine öffentliche
  IP oder einen DynDNS-Namen. Unter Windows beim ersten Start in der Firewall „Zulassen“ klicken.
- **Verschlüsselt (empfohlen bei einer Domain):** Caddy davor setzen (`Caddyfile.beispiel`), dann `wss://` benutzen.

## 3. In der Mod eintragen

Handy → Messenger → oben links auf dein Bitmoji → Server: `ws://<adresse>:25580` (bzw. `wss://<domain>`) → Verbinden.

## Sicherheit und Daten

- **Anmeldung wie bei einem Minecraft-Server:** Die Mod meldet sich mit deinem Minecraft-Konto bei Mojang an, der
  Relay fragt bei Mojang nach. Dein Passwort oder Zugangsschlüssel geht nie an den Relay. Niemand kann sich als
  jemand anderes ausgeben.
- `--offline` schaltet diese Prüfung ab – **nur zum Testen**, dann kann sich jeder jeden Namen geben.
- Gespeichert wird im Ordner `relay-daten`: Namen, Freundschaften, noch nicht zugestellte Nachrichten (danach
  gelöscht) und Storys (nach 24 Stunden gelöscht). Standorte liegen nur im Arbeitsspeicher und verschwinden nach
  10 Minuten ohne Aktualisierung.
- Ohne `wss://` sind die Nachrichten auf dem Weg nicht verschlüsselt. Wer den Relay betreibt, kann Nachrichten lesen.

## Pixelgram (Posts für alle) dauerhaft speichern – Supabase

Pixelgram-Posts, Likes, Kommentare und Profile sieht **jeder**, der mit demselben Relay verbunden ist. Ohne weitere
Einstellung speichert der Relay sie im Ordner `relay-daten/pixelgram`. **Bei Render ist dieser Ordner nach jedem
Neustart leer** – dafür gibt es Supabase (kostenlos):

1. In Supabase dein Projekt öffnen → **SQL Editor** → **New query** → den Inhalt von `relay/supabase-pixelgram.sql`
   einfügen → **Run**. (Legt die Tabellen und den privaten Bild-Speicher „pixelgram“ an. Mehrfach ausführen schadet nicht.)
2. In Supabase → **Project Settings → API Keys**: die **Project URL** und einen **Secret key** (`sb_secret_…`,
   früher „service_role“) kopieren. Den Secret key niemals in die Mod oder auf GitHub schreiben!
3. Bei Render → dein Dienst `handymod-relay` → **Environment** → zwei Variablen anlegen:
   - `SUPABASE_URL` = die Project URL (z. B. `https://abcd.supabase.co`)
   - `SUPABASE_KEY` = der Secret key
   - optional `HANDY_ADMINS` = deine Minecraft-Namen, Komma-getrennt – die dürfen jeden Post und Kommentar löschen
4. Speichern – Render startet den Relay neu. Im Log steht dann `Pixelgram geladen: Supabase (…)`.

**Seit 0.15 sichert der Relay mit denselben zwei Variablen auch die Messenger-Daten** (Freundschaften, Gruppen, noch nicht
zugestellte Nachrichten, Storys) im privaten Bild-Speicher, Datei `messenger/relay.json`: alle 20 Sekunden, wenn sich
etwas geändert hat (bei vielen wartenden Bildern seltener), und beim Herunterfahren. Nach einem Neustart bei Render ist dann alles wieder da. Ohne Supabase
stellen die Mods Freundschaften und Gruppen wie bisher aus ihrer eigenen Kopie wieder her.

Gemeldete Posts: Melden drei verschiedene Spieler einen Post, wird er für alle außer dem Autor ausgeblendet.

## Versionen

Reaktionen, Antworten, Löschen, Standorte, Spiele und die sichere Zustellung brauchen den Relay **ab 0.15** (Protokoll 7).

Anrufe in voller Qualität brauchen den Relay **ab 0.17** (Protokoll 8). Freunde verbinden sich dabei direkt; der Relay
vermittelt nur die Adressen. Klappt das nicht (strenger Router, Firmennetz) oder hat jemand „Direkte Verbindung“ aus, läuft der
Anruf über den Relay. Das sind bis zu 0,9 Mbit/s je Richtung, also höchstens etwa 0,8 GB pro Stunde Videoanruf.

Die Datenbremse (unten) sowie Kamera und Bildschirm in einem Sprachanruf brauchen den Relay **ab 0.18** (Protokoll 9).

Pixelgram braucht den Relay **ab 0.14** (Protokoll 6). Gruppenchats, Sprachnachrichten und Anrufe brauchen den Relay **ab 0.6**. Ältere Relays funktionieren weiter für Chat, Snaps
und Storys; die Mod meldet dann „Server veraltet“. Ein Anruf braucht etwa 8 KB/s pro Richtung.

## Datenbremse

Bei Render sind im Gratis-Tarif zurzeit 5 GB ausgehende Daten im Monat enthalten. Ohne hinterlegte Zahlungsart hält Render den
Dienst danach bis zum Monatsende an, dann geht auch kein Chat mehr. Der Relay zählt deshalb mit:

| Verbraucht | Anrufe über den Server | Direkte Anrufe, Chat |
|---|---|---|
| unter 50 % | Bild bis 0,9 Mbit/s je Richtung | normal |
| ab 50 % | Bild bis 0,22 Mbit/s je Richtung | normal |
| ab 85 % | nur Ton | normal |

- `HANDY_DATEN_GB` legt die Grenze fest, z. B. `100`; `0` = keine Grenze. Ohne Angabe gelten bei Render 5 GB, auf eigenen Servern
  keine Grenze.
- Der Zähler beginnt jeden Monat (UTC) neu. Mit Supabase liegt er in `messenger/verbrauch.json` und übersteht Neustarts, sonst nur
  im Datenordner.
- Den Stand zeigen die Mod (Messenger → Einstellungen → Anrufe) und die Adresse des Relays im Browser. Gezählt wird, was der Relay
  selbst verschickt; genau abgerechnet wird nach dem Wert im Render-Dashboard.

## Optionen

`java -jar handymod-relay.jar [--port 25580] [--daten ordner] [--offline]` – der Port lässt sich auch über die
Umgebungsvariable `HANDY_RELAY_PORT` setzen.
