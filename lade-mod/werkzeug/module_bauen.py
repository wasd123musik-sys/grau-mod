#!/usr/bin/env python3
"""Baut die Module und index.json.

Aufruf: module_bauen.py <klassenpfad.txt> <ausgabe> <minecraft-version> <ordner> [<ordner> ...]
Jeder Unterordner mit modul.json ist ein Modul (Ordnername = Kennung).
"""
import hashlib
import json
import pathlib
import re
import subprocess
import sys
import tempfile
import zipfile


def bauen(ordner, pfad, aus, mc):
    kennung = ordner.name
    if not re.fullmatch(r"[a-z0-9][a-z0-9-]{0,39}", kennung):
        sys.exit(f"Ungueltiger Modulname: {kennung}")
    info = json.loads((ordner / "modul.json").read_text("utf-8"))
    quellen = sorted(ordner.glob("src/**/*.java"))

    # Stand = Pruefsumme der Quellen. Aendert sich nichts, wird im Spiel auch nicht gefragt.
    h = hashlib.sha256()
    for d in sorted(p for p in ordner.rglob("*") if p.is_file()):
        h.update(d.relative_to(ordner).as_posix().encode() + b"\0" + d.read_bytes() + b"\0")

    with tempfile.TemporaryDirectory() as t:
        t = pathlib.Path(t)
        subprocess.run(["javac", "--release", "25", "-encoding", "UTF-8", "-g", "-Xlint:all,-classfile,-processing",
                        "-proc:none", "-cp", pfad, "-d", str(t), *map(str, quellen)], check=True)
        dateien = {p.relative_to(t).as_posix(): p.read_bytes() for p in t.rglob("*") if p.is_file()}
    for p in (ordner / "res").rglob("*") if (ordner / "res").is_dir() else []:
        if p.is_file():
            dateien[p.relative_to(ordner / "res").as_posix()] = p.read_bytes()
    if info["klasse"].replace(".", "/") + ".class" not in dateien:
        sys.exit(f"{kennung}: Klasse {info['klasse']} fehlt")

    jar = aus / f"{kennung}.jar"
    with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED) as z:
        for name in sorted(dateien):
            z.writestr(zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0)), dateien[name], zipfile.ZIP_DEFLATED)
    return {"id": kennung, "name": info["name"], "beschreibung": info["beschreibung"], "version": info["version"],
            "neu": info.get("neu", ""), "klasse": info["klasse"], "api": info["api"], "minecraft": mc,
            "sha256": hashlib.sha256(jar.read_bytes()).hexdigest(), "stand": h.hexdigest()}


def main():
    pfad = pathlib.Path(sys.argv[1]).read_text("utf-8").strip()
    aus = pathlib.Path(sys.argv[2])
    aus.mkdir(parents=True, exist_ok=True)
    liste = [bauen(m.parent, pfad, aus, sys.argv[3])
             for wurzel in sys.argv[4:] for m in sorted(pathlib.Path(wurzel).glob("*/modul.json"))]
    (aus / "index.json").write_text(json.dumps({"module": liste}, ensure_ascii=False, indent=2) + "\n", "utf-8")
    for m in liste:
        print(f"{m['id']} {m['version']} {m['stand'][:12]}")


main()
