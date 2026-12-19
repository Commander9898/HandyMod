# Eingebettete Fremd-Software

## MCEF Modern (Minecraft Chromium Embedded Framework)

Die HandyMod-JAR enthält unverändert die Mod **MCEF Modern** von DimasKama
(`META-INF/jars/mcef-modern.jar`, Version siehe `mcef_version` in `gradle.properties`).
Sie stellt den Chromium-Browser für die Browser-App bereit.

- Lizenz: GNU Lesser General Public License v2.1 (LGPL-2.1). Der vollständige Lizenztext liegt in der
  eingebetteten JAR (`LICENSE_mcef-modern`).
- Quelltext: https://github.com/DimasKama/mcef-modern
- Die eingebettete JAR kann ersetzt werden: Eine separat in den mods-Ordner gelegte, neuere MCEF-Modern-Version
  hat Vorrang (Fabric lädt die höhere Version).
- Enthält ihrerseits java-cef (BSD-Lizenz) und jcefmaven (Apache-2.0). Chromium selbst (BSD und weitere
  Open-Source-Lizenzen) wird von MCEF beim ersten Start heruntergeladen und nicht mit der HandyMod verteilt.

Die HandyMod ändert MCEF nicht. Sie entfernt lediglich beim Start von Chromium den Schalter
`--disable-web-security` (über ein Mixin), damit der normale Same-Origin-Schutz von Chrome aktiv bleibt,
und setzt die Sprache von Chromium auf die Minecraft-Sprache.

## ffmpeg (wird nur bei Bedarf heruntergeladen)

Für das Umwandeln von H.264-Videos lädt die Browser-App beim ersten Bedarf ffmpeg (LGPL-Build, `ffmpeg-master-latest-*-lgpl`)
von https://github.com/BtbN/FFmpeg-Builds herunter und prüft die SHA-256-Prüfsumme. ffmpeg ist nicht in der HandyMod-JAR
enthalten. Lizenz: GNU LGPL 2.1 oder neuer, Quelltext: https://ffmpeg.org. Ein vorhandenes ffmpeg im PATH wird bevorzugt.
