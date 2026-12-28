package module.natur;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Malt alle Block-Texturen, die nicht von Hand gemacht sind, aus den Originalen des eigenen Spiels nach.
 * Das passiert nur auf diesem Computer; Originale werden nirgends hochgeladen.
 */
final class Rest {
    private Rest() {
    }

    /** Gibt die Pfade der gemalten Texturen zurueck. */
    static List<String> malen(Minecraft mc, Path ziel, Set<String> vonHand) throws IOException {
        PackResources original = mc.getVanillaPackResources().fullResources();
        Map<Identifier, IoSupplier<InputStream>> alle = new TreeMap<>();
        for (String ordner : new String[]{"textures/block", "textures/entity", "textures/item"}) {
            original.listResources(PackType.CLIENT_RESOURCES, "minecraft", ordner, alle::put);
        }
        List<String> fertig = new ArrayList<>();
        for (Map.Entry<Identifier, IoSupplier<InputStream>> e : alle.entrySet()) {
            String pfad = e.getKey().getPath();
            if (!pfad.endsWith(".png") || vonHand.contains(pfad) || !istBlock(pfad)) {
                continue;
            }
            IoSupplier<InputStream> meta = alle.get(e.getKey().withSuffix(".mcmeta"));
            if (meta == null) {
                meta = original.getResource(PackType.CLIENT_RESOURCES, e.getKey().withSuffix(".mcmeta"));
            }
            Path datei = ziel.resolve("assets/minecraft/" + pfad);
            Files.createDirectories(datei.getParent());
            try (InputStream in = e.getValue().get(); NativeImage bild = NativeImage.read(in)) {
                int b = bild.getWidth();
                int h = bild.getHeight();
                if (b > 128 || b * h > 128 * 1024) {
                    continue; // schon fein genug
                }
                if (pfad.startsWith("textures/item/empty_")) {
                    continue;
                }
                String name = pfad.substring(pfad.lastIndexOf('/') + 1, pfad.length() - 4);
                if (pfad.startsWith("textures/entity/")) {
                    name = pfad.split("/")[2] + "_" + name;
                } else if (pfad.startsWith("textures/item/")) {
                    name = "item_" + name;
                }
                // Bewegte Texturen bestehen aus untereinander liegenden Bildern: jedes einzeln malen
                int bh = meta != null && h > b && h % b == 0 ? b : h;
                int[] q = bild.getPixels();
                int f = Maler.FAKTOR;
                try (NativeImage neu = new NativeImage(b * f, h * f, false)) {
                    for (int oben = 0; oben < h; oben += bh) {
                        int[] teil = new int[b * bh];
                        System.arraycopy(q, oben * b, teil, 0, teil.length);
                        int[] z = Maler.malen(teil, b, bh, name);
                        for (int y = 0; y < bh * f; y++) {
                            for (int x = 0; x < b * f; x++) {
                                neu.setPixel(x, oben * f + y, z[y * b * f + x]);
                            }
                        }
                    }
                    neu.writeToFile(datei);
                }
            }
            if (meta != null) {
                try (InputStream in = meta.get()) {
                    // Feste Bildgroessen in der Beschreibung passen nicht mehr: dann lieber das Original lassen
                    String text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                    if (text.contains("\"width\"") || text.contains("\"height\"")) {
                        Files.deleteIfExists(datei);
                        continue;
                    }
                    Files.writeString(datei.resolveSibling(datei.getFileName() + ".mcmeta"), text);
                }
            }
            fertig.add(pfad);
        }
        return fertig;
    }

    /** Aus "entity" nur das, was als Block in der Welt steht. */
    private static boolean istBlock(String p) {
        return p.startsWith("textures/block/")
                || p.matches("textures/entity/equipment/(humanoid|humanoid_leggings|humanoid_baby|wings|horse_body|wolf_body|nautilus_body)/.*")
                || p.matches("textures/item/[a-z_]*(helmet|chestplate|leggings|boots|horse_armor|wolf_armor|elytra|shield|sword|pickaxe|axe|shovel|hoe|spear|mace|trident|bow[a-z_0-9]*|_ingot|_nugget|diamond|emerald)\\.png")
                || p.matches("textures/entity/(chest|bed|shulker|signs|bell|decorated_pot|conduit)/.*")
                || p.matches("textures/entity/(chest|bed|bell|conduit|enchant|lectern)[a-z_]*\\.png");
    }
}
