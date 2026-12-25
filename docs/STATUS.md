# Status

Stand: Dezember 2026, Version 1.0.0, Minecraft 26.3, Fabric Loader 0.20.1, Fabric API 0.166.2+26.3.

## Build und Tests

- `./gradlew build` läuft fehlerfrei durch (JDK 25).
- 34 Unit-Tests in `src/test`, 33 bestanden, 1 übersprungen (`RealDataImportTest` braucht echte
  Bedrock-Dateien, Aufruf mit `-Pbtb.realdata=<ordner>`). Abgedeckt:
  - Geometrie (alt und neu, Box-/Per-Face-UV), Molang, Animationen
  - Pack lesen, schreiben und prüfen: doppelte IDs, Pfad-Ausbruch, defekte PNGs, Archivgrenzen
  - Bedrock-Importer: Persona, Skin-Pack-Accessoires, verschlüsselte Inhalte
  - Skins: `.btbskin`, PNG-Import, Slim-Erkennung, 64×32, Bedrock-Skin-Packs
  - Sync-Protokoll: Chunking, Grenzen, Server-Prüfung
  - Skin-Pack-Export (`.mcpack` schreiben und wieder einlesen), Kleidung zusammensetzen
  - Vorschaubilder; beide Sprachdateien (gültiges JSON, gleiche Schlüssel und Platzhalter)
- Spieltests liefen automatisiert im echten Client (`AutoTest`, Xvfb, Software-Rendering) mit Screenshots.

## Im Spiel geprüft

| Bereich | Ergebnis |
|---|---|
| Alle 38 Starter-Cosmetics | rendern an der richtigen Stelle, von vorne und hinten geprüft (Rücken-Teile) |
| Lichtschein, Partikel, Animationen | Fackel, Feuer-Halo, Eis-Tiara, Heiligenschein, Flügel |
| Garderobe | Kategorien, Untertypen, Suche, Favoriten, Outfits, Konflikte, Farben, Ansichten |
| Anpassen | Verschieben und Skalieren, live in Vorschau und Welt |
| Skins | Standard-Skins und Bedrock-Skin-Pack mit Zusatzteilen in der Welt getragen (PNG-Import per Unit-Test) |
| 3D-Hautebenen | an/aus, Voxel an Ärmeln, Jacke und Haaren |
| Import | Demo-Pack installiert; Pack mit belegter ID wird blockiert, „Umbenennen“ installiert es mit neuer ID |
| Bedrock-Import | Accessoires aus einem unverschlüsselten Skin-Pack |
| Multiplayer | dedizierter Server und zwei Clients: Bob sieht Alices Starter-Cosmetics und ihre eigene Krone (per Hash übertragen) |
| Menüfigur | Haupt- und Pausenmenü, Drehen mit der Maus, Button zur Garderobe |
| Charakter | Grund-Skin, Kleidung pro Slot mit Farbe, Körperproportionen, Augen und Münder (Blinzeln, Spucke) |
| Emotes | alle 20 als Keyframe-Animationen (Körper trägt Kopf und Arme, Sprünge, Hüftschwung), mit Gegenständen und Partikeln, Fernrohr am Auge, Rüstung folgt; Rad, Direkttasten, Reiter „Emotes“ mit Abspielen an der Figur |
| Emote-Editor | eigene Emotes aus Keyframes (8 Körperteile inkl. Figur drehen/bewegen), Zeitleiste, Regler, Spiegeln, Kopieren/Einfügen, Gegenstand; gespeichert in `config/btb_skinstudio/emotes/`, auf dem Rad nutzbar, Multiplayer per Inhalts-Hash (`c_…`) mit Daten, Cinematics-Replays (Server speichert sie im Weltordner) |
| Skin-Packs | BTB Skins (Holzfäller auf Steve), Packs aus einer mcpelauncher-Installation und aus einem Ressourcenpaket |
| Katalog | Index geladen, zwei Packs heruntergeladen und als Sammlung angezeigt |
| Skin-Pack-Builder | `.mcpack` erstellt und wieder geladen |
| Rüstung | Helm: nur Brille sichtbar; Brustpanzer: Rucksack sitzt dahinter; Elytren |
| Themen-Packs | Winterzauber, Halloween, Piraten in der Welt |
| Blinzeln | Steve, Alex, Kai, Noor und alle BTB-Skins: Augen werden gefunden und geschlossen, Haare/Augenbrauen bleiben |
| 3D-Hautebenen | dezentere Tiefe, pro Körperteil an/aus in den Einstellungen |
| Emote-Rad mit Maus | Richtung wählt das Segment (auch außerhalb des Rings), Klick spielt |
| Vorschaubilder | Tiefenpuffer statt Flächen-Sortierung: keine Löcher mehr an Gürtel, Bart, Handschuhen, Augen usw. |
| Echte Mausklicks | Tabs, Karten (anprobieren/anlegen), Einstellungs-Schalter, Emote-Rad per Klick (Minecraft 26 nutzt SDL3-Tastennummern) |
| GUI-Größe „Auto“/4 | BTB-Menüs wechseln automatisch auf eine passende GUI-Größe, nichts überlappt |
| Scrollen | Listen enden am letzten Eintrag, kein Springen beim Weiterscrollen |
| Not Enough Animations 1.12.7 | Emotes in Welt, Rad und Garderobe |
| BTB Cinematics | Replay aufgenommen und abgespielt: Puppe mit BTB-Skin, Cosmetics und dem aufgenommenen Emote |
| Sprachen | Oberfläche komplett auf Deutsch und Englisch geprüft |
| Entity Model Features 3.3.17 + Fresh Animations Player | Laufen, Fliegen, Emotes und Ghast-Tanz mit Cosmetics; Menüfiguren ruhig (Emote-Pose nach der EMF-Animation, Cosmetics folgen der gezeichneten Pose) |
| Charakter-Editor (neu) | Basis-Raster mit eigenen Körpern und Standard-Skins, Irokese/Lockig auf Steve ohne alte Haare, neue Münder, „Kein Bart“, zweizeilige Farbreihe, Blinzeln mit Zähnen und Vollbart |
| Skin-Packs mit eigenem Körpermodell | „The Nightmare Before Christmas“ aus dem Katalog: Jack Skellington und Sally werden auf das Java-Modell umgerechnet und richtig angezeigt |
| Export & Teilen | Sammlung (`.btbskin`) mit Skin-Pack und eigenem Emote exportiert, gelöscht und wieder importiert |
| Hauptmenü | große Figur, Name direkt über dem Kopf, gewähltes Cape vor dem Betreten einer Welt |

## Bekannte Einschränkungen

- **Marketplace-Inhalte** sind verschlüsselt und werden nicht importiert. Die Mod erkennt sie und erklärt das.
- **Java-Spieler suchen** braucht Zugriff auf die Mojang-Dienste; in der Testumgebung war das gesperrt, die
  Funktion ist daher nur bis zur Anfrage geprüft (Fehlermeldung bei fehlendem Netz).
- **Controller:** Das Emote-Rad liest das Gamepad direkt über SDL (Stick, Ⓐ, Ⓑ, Steuerkreuz ↓). In der
  Testumgebung gab es keinen Controller; geprüft ist nur, dass ohne Controller nichts stört.
- **Katalog-Packs** gehören den jeweiligen Rechteinhabern. Die Mod liefert sie nicht aus, sondern lädt sie
  erst auf Klick von der im Katalog genannten Quelle.
- **Bedrock-Suche auf dem PC:** Die Pfade für Windows (Store/GDK, Preview) entsprechen den bekannten
  Installationsorten, wurden aber nur unter Linux (mcpelauncher-Struktur) getestet, nicht auf einem echten Windows-PC.
- **Character-Creator-Teile (Persona):** Der Import ist mit nachgebauten Testdaten geprüft. Echte
  Persona-Dateien sind meist Teil verschlüsselter Inhalte und standen nicht zur Verfügung.
- **3D-Hautebenen und Blinzeln** funktionieren nur für Skins, deren Bild die Mod selbst kennt: Standard-Skins,
  importierte Skins, Skin-Packs und Skins von Mitspielern mit Mod. Der Account-Skin wird vom Spiel direkt auf
  die Grafikkarte geladen; seine Pixel sind für die Mod nicht lesbar.
- **Skin-Sync im Multiplayer** ist per Unit-Test und Protokolltest abgesichert. Im Mehrspieler-Spieltest wurde
  nur der Cosmetic-Sync mit zwei Clients geprüft.
- Spieler ohne Mod sehen weder Cosmetics noch BTB-Skins. Das ist kein Fehler: Die Mod ändert nichts am
  Vanilla-Protokoll.
- Bedrock-`poly_mesh` und Partikeleffekte aus Bedrock-Dateien werden nicht übernommen.
- Lichtschein ist ein optischer Effekt und beleuchtet die Welt nicht.

## Offen / Ideen

- Spieltest der Bedrock-Suche auf Windows
- Skin-, Emote- und Körper-Sync mit zwei Clients im Spiel prüfen
- Java-Spielersuche mit echtem Netz und Controlify mit Controller testen
- Optional: Server-Konfiguration (Größenlimits, erlaubte Packs)
