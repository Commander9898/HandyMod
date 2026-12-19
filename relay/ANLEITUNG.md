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

## Versionen

Gruppenchats, Sprachnachrichten und Anrufe brauchen den Relay **ab 0.6**. Ältere Relays funktionieren weiter für Chat, Snaps
und Storys; die Mod meldet dann „Server veraltet“. Ein Anruf braucht etwa 8 KB/s pro Richtung.

## Optionen

`java -jar handymod-relay.jar [--port 25580] [--daten ordner] [--offline]` – der Port lässt sich auch über die
Umgebungsvariable `HANDY_RELAY_PORT` setzen.

## Kostenlos bei Render.com (ohne eigenen Server)

1. Auf render.com mit GitHub anmelden.
2. **New → Blueprint** → dieses Repository wählen → **Apply**. Render baut den Relay aus `relay/Dockerfile.render`.
3. Die Adresse oben auf der Seite des Dienstes kopieren, z. B. `https://handymod-relay.onrender.com`.
4. In der Mod als Server eintragen: `wss://handymod-relay.onrender.com` (ohne Port).

Grenzen des Gratis-Plans: Der Dienst schläft nach etwa 15 Minuten ohne Verbindung ein, das Aufwachen dauert
rund eine Minute. Bei jedem Neustart gehen gespeicherte Daten (Freundschaften, ungelesene Nachrichten, Storys)
verloren.
