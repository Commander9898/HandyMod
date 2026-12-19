@echo off
rem HandyMod-Relay unter Windows starten (Java 21 oder neuer muss installiert sein).
rem Liegt diese Datei neben handymod-relay-<version>.jar, einfach doppelklicken.
cd /d "%~dp0"
for %%f in (handymod-relay-*.jar) do set JAR=%%f
if "%JAR%"=="" (
  echo handymod-relay-*.jar nicht gefunden.
  pause
  exit /b 1
)
java -Xmx256m -jar "%JAR%" --port 25580 --daten relay-daten
pause
