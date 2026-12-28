# Mods für Minecraft 26.3 (Fabric)

GitHub baut alles automatisch. Die fertigen `.jar`-Dateien liegen unter **Releases** (rechts auf der Seite).
Einbauen: `.jar` in CurseForge im Profil in den Ordner `mods` legen.

## Lade-Mod (`lade-mod/`)
Einmal installieren, danach kommen neue Funktionen im laufenden Spiel dazu.
Alle 30 Sekunden sieht sie im Zweig `module` nach und fragt, ob etwas Neues geladen werden soll.

- **J** laden, **N** nicht jetzt, **K** Menü (laden, an/aus, einstellen, deinstallieren)

### Neues Modul anlegen (für Claude)
1. Ordner `module/<name>/` mit `modul.json` und `src/module/<name>/….java` anlegen (Vorbild: `module/licht`).
2. Die Klasse setzt `de.lademod.api.Modul` um und meldet alles über `Kontext` an: Tick, Anzeige, Taste, Schalter,
   Regler, Befehl, Fabric-Ereignis. Beim Ausschalten räumt die Lade-Mod das selbst auf.
3. Bei Änderungen `version` erhöhen und bei `neu` kurz schreiben, was neu ist. Steht im Spiel in der Frage.
4. Auf `main` hochladen. Nach etwa einer Minute kommt die Frage im Spiel.

Nicht möglich ohne Neustart: neue Blöcke, Items, Tiere und neue Mixins (die gehören in die Lade-Mod selbst).
Die Klassen von Minecraft und Fabric stehen im Zweig `klassen`.

## Flug-Mod (`flug-mod/`)
Fliegen, Tempo, Auto-MLG, Kisten-ESP, Erz-X-Ray.

## Grau-Mod (`mod/`)
Alle Blöcke sind grau, Inventar und Hotbar sind durchsichtig.
