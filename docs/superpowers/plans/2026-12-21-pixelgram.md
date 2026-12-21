# Pixelgram Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Instagram-ähnliche App „Pixelgram“: Posts für alle auf dem Relay, Likes, Kommentare, Profil mit Beschreibung; dauerhaft gespeichert in Supabase.

**Architecture:** Relay bekommt `Pixelgram` (Logik + Arbeitsspeicher) hinter einem `PixelgramLager` (lokal oder Supabase-REST). Mod bekommt Paket `pixelgram` (Zustand + Seiten), angebunden an `Relay` und an Kamera/Editor des Messengers.

**Tech Stack:** Java 21, Fabric 1.21.11 (Mojang-Mappings), Gson, java.net.http, JUnit 5.

**Spec:** `docs/superpowers/specs/2026-12-21-pixelgram-design.md`

## Global Constraints
- Bildtext/Kommentar ≤ 300 Zeichen, Beschreibung ≤ 150, ≤ 30 Posts pro Spieler und 24 h, Bild ≤ `RelayServer.MAX_BILD`, nur PNG.
- Ab 3 Meldungen verschiedener Spieler ist ein Post ausgeblendet (nicht im Feed, nicht im Profil anderer).
- Relay-Protokoll 6; Mod zeigt bei älterem Relay „Server veraltet“.
- Supabase nur auf dem Relay: `SUPABASE_URL`, `SUPABASE_KEY`; `sb_…`-Schlüssel nur im `apikey`-Header, alte JWT-Schlüssel zusätzlich als `Authorization: Bearer`.
- Texte deutsch, Namen deutsch wie im restlichen Code.

## Review Focus
- Relay-Neustart mit Supabase: Feed, Likes, Kommentare, Profile sind danach wieder da → Test `SupabaseLagerTest` (Fake-HTTP-Server) lädt, was vorher geschrieben wurde.
- Supabase nicht erreichbar beim Schreiben: Client bekommt Fehlermeldung, Arbeitsspeicher bleibt unverändert → Test `PixelgramTest.lagerFehlerAendertNichts`.
- Fremde Posts/Kommentare löschen: wird ignoriert → `PixelgramTest.nurEigeneLoeschen`.
- Doppelte Likes / Like auf gelöschten Post: Zahl bleibt korrekt → `PixelgramTest.likeDoppelt`.
- Viele Posts: Feed kommt seitenweise (20) ab Zeitstempel → `PixelgramTest.feedSeiten`.

---

### Task 1: Relay – Lager und Logik
**Files:** Create `relay/.../PixelgramLager.java`, `LokalesLager.java`, `SupabaseLager.java`, `Pixelgram.java`; Test `relay/src/test/.../PixelgramTest.java`, `SupabaseLagerTest.java`; Create `relay/supabase-pixelgram.sql`.

**Produces:** `PixelgramLager { Stand laden(); void post(Post,byte[]); byte[] bild(String id); void postWeg(String id); void like(String post,String uuid,boolean an); void kommentar(Kommentar); void kommentarWeg(String id); void profil(Profil); void melden(String post,String uuid,long zeit); }`; `Pixelgram` mit Methoden je Protokollbefehl, die `JsonObject`-Antworten bzw. Rundsendungen liefern.

- [ ] Tests schreiben (Feed-Seiten, Like doppelt, nur eigene löschen, Melden ab 3 blendet aus, Limit 30/Tag, Lagerfehler ändert nichts, Supabase-Anfragen-Format über `com.sun.net.httpserver`).
- [ ] Tests laufen lassen → FAIL.
- [ ] Implementieren; `./gradlew test` in `relay/` → PASS.
- [ ] Commit.

### Task 2: Relay – Protokoll anbinden
**Files:** Modify `RelayServer.java` (PROTOKOLL 6, `pg_*`-Fälle, Lager-Auswahl in `main`, Profil-Name/Skin beim Login), `relay/ANLEITUNG.md`; Test `RelayServerTest.java` (Ende-zu-Ende: zwei Clients, Post, Like, Kommentar live).
- [ ] Test → FAIL; implementieren → PASS; Commit.

### Task 3: Mod – Zustand und Netzwerk
**Files:** Create `src/main/java/.../pixelgram/Pixelgram.java` (Posts, Kommentare, Profile, Bild-Cache `messenger/pixelgram/<id>.png`, Senden/Empfangen); Modify `messenger/Relay.java` (`pg_bild` im Netzwerk-Thread, Rest an `Pixelgram.verarbeiten`, `PROTOKOLL`, `serverPixelgram()`); Test `src/test/.../pixelgram/PixelgramZustandTest.java`.
- [ ] Test → FAIL; implementieren → PASS; Commit.

### Task 4: Mod – Seiten und App
**Files:** Create `pixelgram/PixelgramSeite.java` (Feed/Profil-Tabs, +), `PostKarte.java`, `PostSeite.java` (Kommentare), `ProfilSeite.java`, `NeuerPostSeite.java`; Modify `ErweiterungsApps.java`, `SnapEditor.java`/`MessengerSeite.java` (Post-Modus „@post“), `EmpfaengerWahl.java`/`FotoSeite.java` („Als Post teilen“); Icon `app_pixelgram.png`.
- [ ] `./gradlew compileJava test` → PASS; Vorschau-Screenshot prüfen; Commit.

### Task 5: Version und Release
- [ ] `handymod_neue_version=0.14.0`, README/ANLEITUNG ergänzen, Gesamt-Build, Review, push → Release-Workflow.
