# Pixelgram – Instagram im Handy (Design)

## Warum
Alle, die die HandyMod haben, sollen eine gemeinsame Pinnwand haben: Fotos mit der Snap-Kamera machen, posten,
und jeder (nicht nur Freunde) sieht, liked und kommentiert sie. Dazu ein eigenes Profil mit Beschreibung.

## Ziele
- Neue App „Pixelgram“ (Kategorie „Soziale Netzwerke“), drei Bereiche: Feed, Neuer Post (+), Profil.
- Posts mit Foto (Snap-Kamera inkl. Filter/Sticker/Text, oder aus der Galerie) und Bildtext.
- Jeder auf demselben Relay sieht alle Posts; Like (Herz, auch Doppelklick aufs Bild), Kommentare.
- Profil: Bitmoji, Name, Beschreibung (bearbeitbar), Raster der eigenen Posts; Profile anderer per Klick auf den Namen.
- Eigene Posts/Kommentare löschen; Post-Autor darf Kommentare unter seinem Post löschen.
- Melden-Knopf: ab 3 Meldungen verschiedener Spieler wird ein Post automatisch ausgeblendet.
- Mitteilung, wenn jemand deinen Post liked oder kommentiert.
- Posts bleiben dauerhaft (auch nach Neustart/Update des Relays bei Render).

## Nicht-Ziele
Folgen/Abos, Direktnachrichten (gibt's im Messenger), Videos, Storys (gibt's im Messenger), Hashtags, Suche.

## Anti-Ziele
- Posts verschwinden nach Relay-Neustart → genau das darf nicht passieren.
- Der Supabase-Schlüssel landet in der Mod (dann könnte jeder alles löschen/fälschen) → Schlüssel nur auf dem Relay.

## Ansätze
1. **Relay speichert in Supabase (gewählt).** Clients reden wie bisher nur mit dem Relay (Mojang-Anmeldung bleibt
   der Echtheitsnachweis). Der Relay schreibt Posts, Likes, Kommentare, Profile in Supabase-Tabellen und Bilder in
   Supabase Storage (Umgebungsvariablen `SUPABASE_URL`, `SUPABASE_KEY` bei Render). Ohne diese Variablen speichert er
   lokal in `relay-daten/pixelgram` (zum Testen / eigener Server).
2. Mod spricht direkt mit Supabase: braucht öffentlichen Schlüssel in der Mod, keine echte Anmeldung → jeder könnte
   als jeder posten. Verworfen.
3. Nur Relay-Festplatte: bei Render nach jedem Neustart weg. Verworfen.

## Wie (festgelegt)
- Relay-Protokoll 6: `pg_feed`, `pg_post`, `pg_bild`, `pg_loeschen`, `pg_like`, `pg_kommentar`, `pg_kommentare`,
  `pg_kommentar_loeschen`, `pg_profil`, `pg_profil_text`, `pg_melden`. Änderungen gehen live an alle Online-Clients.
- Relay hält alles im Arbeitsspeicher (beim Start einmal aus dem Lager geladen), schreibt jede Änderung zuerst ins
  Lager und meldet sie dann. Bilder werden erst bei Bedarf geholt.
- Grenzen: Bildtext/Kommentar ≤ 300 Zeichen, Beschreibung ≤ 150, höchstens 30 Posts pro Spieler und Tag, Bild ≤ MAX_BILD.
- Supabase-Tabellen per SQL-Datei `relay/supabase-pixelgram.sql` (einmal im SQL-Editor ausführen), RLS an ohne
  Regeln → nur der Secret-Key des Relays kommt dran. Bucket `pixelgram` privat.
- Mod: Kamera des Messengers im „Post-Modus“; im Snap-Editor heißt der Knopf dann „Weiter ➤“ und führt zur
  „Neuer Post“-Seite (Vorschau + Bildtext + Teilen). Im „Senden an …“-Blatt gibt es zusätzlich „Als Post teilen“.

## Dem Bauenden überlassen
Layout-Details, Farben (Instagram-ähnlicher Verlauf im Icon), Seitengröße beim Nachladen des Feeds (20).
