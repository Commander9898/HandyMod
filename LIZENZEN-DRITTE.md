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

## Concentus (Opus in reinem Java)

Für den Ton in Anrufen enthält die HandyMod-JAR unverändert **Concentus** 1.0.2 von Logan Stromberg
(`META-INF/jars/concentus.jar`, Maven: `io.github.jaredmdobson:concentus`), eine Java-Fassung des Opus-Codecs.
Quelltext: https://github.com/lostromb/concentus

```
Copyright (c) by various holding parties, including (but not limited to): 
Skype Limited, Xiph.Org Foundation, CSIRO, Microsoft Corporation,
Jean-Marc Valin, Gregory Maxwell, Mark Borgerding, Timothy B. Terriberry,
Logan Stromberg. All rights are reserved by their respective holders.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

* Redistributions of source code must retain the above copyright notice, this
  list of conditions and the following disclaimer.

* Redistributions in binary form must reproduce the above copyright notice,
  this list of conditions and the following disclaimer in the documentation
  and/or other materials provided with the distribution.

* Neither the name of Internet Society, IETF or IETF Trust, nor the
   names of specific contributors, may be used to endorse or promote
   products derived from this software without specific prior written
   permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.


This repository and its redistributable packages contain independently compiled
versions of the Opus C reference library, which is maintained by Xiph.org and the
Opus open-source contributors. The source code for these libraries is freely available
at https://gitlab.xiph.org/xiph/opus/-/tags/v1.5.2, and all binaries are being
redistributed to you under the same terms of the general Opus license dictated above.
```

## ffmpeg (wird nur bei Bedarf heruntergeladen)

Für das Umwandeln von H.264-Videos laden Browser und TikTok-App beim ersten Bedarf ffmpeg herunter. Unter Windows und Linux (x64) ist
das FFmpeg 7.1.1 aus den JavaCPP Presets von Bytedeco (LGPL-Variante, `org.bytedeco:ffmpeg:7.1.1-1.5.12` aus Maven Central, feste
SHA-256-Prüfsumme, Quelltext: https://github.com/bytedeco/javacpp-presets). Geht das nicht, ist es der LGPL-Build
`ffmpeg-master-latest-*-lgpl` von https://github.com/BtbN/FFmpeg-Builds, ebenfalls mit Prüfung der SHA-256-Prüfsumme. ffmpeg ist nicht in der HandyMod-JAR
enthalten. Lizenz: GNU LGPL 2.1 oder neuer, Quelltext: https://ffmpeg.org. Ein vorhandenes ffmpeg im PATH wird bevorzugt.
