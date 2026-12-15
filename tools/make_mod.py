"""Baut die Grau-Mod aus der originalen Minecraft-Client-Jar.

- Jede Block-Textur (assets/minecraft/textures/block/*.png) wird einfarbig grau,
  die Durchsichtigkeit (z. B. bei Glas, Blumen, Blaettern) bleibt erhalten.
- Inventar-Texturen (gui/container/...) und die Hotbar werden halb durchsichtig.

Aufruf: python3 make_mod.py <client.jar> <mod-ordner> <ausgabe.jar> <mc-version>
"""
import io
import json
import sys
import zipfile

from PIL import Image

GRAU = (128, 128, 128)
INVENTAR_DECKKRAFT = 0.40  # 40 % sichtbar
HOTBAR_DECKKRAFT = 0.55

BLOCK_PREFIX = "assets/minecraft/textures/block/"
GUI_PREFIXE = (
    "assets/minecraft/textures/gui/container/",
)
HOTBAR_DATEIEN = (
    "assets/minecraft/textures/gui/sprites/hud/hotbar.png",
    "assets/minecraft/textures/gui/sprites/hud/hotbar_offhand_left.png",
    "assets/minecraft/textures/gui/sprites/hud/hotbar_offhand_right.png",
)


def grau(daten: bytes) -> bytes:
    bild = Image.open(io.BytesIO(daten)).convert("RGBA")
    alpha = bild.getchannel("A")
    neu = Image.new("RGBA", bild.size, GRAU + (255,))
    neu.putalpha(alpha)
    return speichern(neu)


def durchsichtig(daten: bytes, faktor: float) -> bytes:
    bild = Image.open(io.BytesIO(daten)).convert("RGBA")
    r, g, b, a = bild.split()
    a = a.point(lambda v: int(v * faktor))
    return speichern(Image.merge("RGBA", (r, g, b, a)))


def speichern(bild: Image.Image) -> bytes:
    puffer = io.BytesIO()
    bild.save(puffer, format="PNG")
    return puffer.getvalue()


def main() -> None:
    client_jar, mod_ordner, ausgabe, mc_version = sys.argv[1:5]
    zaehler = {"bloecke": 0, "inventar": 0, "hotbar": 0}

    with zipfile.ZipFile(client_jar) as quelle, zipfile.ZipFile(
        ausgabe, "w", zipfile.ZIP_DEFLATED
    ) as ziel:
        with open(f"{mod_ordner}/fabric.mod.json", encoding="utf-8") as f:
            info = f.read().replace("MC_VERSION_PLACEHOLDER", "~" + mc_version)
        json.loads(info)  # pruefen, ob gueltig
        ziel.writestr("fabric.mod.json", info)

        for name in quelle.namelist():
            if name.startswith(BLOCK_PREFIX):
                if name.endswith(".png"):
                    ziel.writestr(name, grau(quelle.read(name)))
                    zaehler["bloecke"] += 1
                elif name.endswith(".png.mcmeta"):
                    # Animations-Infos mitnehmen, damit animierte Bloecke weiter passen
                    ziel.writestr(name, quelle.read(name))
            elif name.startswith(GUI_PREFIXE):
                if name.endswith(".png"):
                    ziel.writestr(name, durchsichtig(quelle.read(name), INVENTAR_DECKKRAFT))
                    zaehler["inventar"] += 1
                elif name.endswith(".mcmeta"):
                    ziel.writestr(name, quelle.read(name))
            elif name in HOTBAR_DATEIEN:
                ziel.writestr(name, durchsichtig(quelle.read(name), HOTBAR_DECKKRAFT))
                zaehler["hotbar"] += 1
            elif name.startswith("assets/minecraft/textures/gui/sprites/hud/hotbar") and name.endswith(".mcmeta"):
                ziel.writestr(name, quelle.read(name))

    print("Fertig:", zaehler)
    if zaehler["bloecke"] == 0:
        sys.exit("Keine Block-Texturen gefunden - Pfade in dieser Version anders?")


if __name__ == "__main__":
    main()
