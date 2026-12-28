package module.natur;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Leistungsbremse: Halme, Laubbueschel und Uebergaenge gibt es nur in 16er-Wuerfeln nahe an der Kamera.
 * Neu gebaut wird immer nur ein bisschen pro Tick, zuerst da, wo man hinschaut; hinter einem erst danach.
 */
final class Naehe {
    private static final Set<Long> DETAIL = ConcurrentHashMap.newKeySet();

    private ClientLevel welt;
    private int tick;
    private int weite; // tatsaechlich benutzt, in Bloecken
    private int gewuenscht;
    private int langsam;
    private int schnell;
    private int deckel = Integer.MAX_VALUE;
    private int deckelBis;
    private final List<Long> dazu = new ArrayList<>();
    private final List<Long> weg = new ArrayList<>();

    /** Wird beim Bauen der Welt aus mehreren Threads gefragt. */
    static boolean nah(BlockPos p) {
        return DETAIL.contains(SectionPos.asLong(p));
    }

    static void leeren() {
        DETAIL.clear();
    }

    int weite() {
        return weite;
    }

    void tick(Minecraft mc, int wunsch, boolean automatisch) {
        if (mc.level != welt) {
            welt = mc.level;
            DETAIL.clear();
            dazu.clear();
            weg.clear();
        }
        Entity k = mc.getCameraEntity();
        if (welt == null || k == null || mc.gui.overlay() != null) {
            return;
        }
        tick++;
        if (wunsch != gewuenscht) {
            gewuenscht = wunsch;
            weite = wunsch;
            deckel = Integer.MAX_VALUE;
        }
        if (automatisch) {
            anpassen(mc);
        } else {
            weite = gewuenscht;
        }
        if (tick % 5 == 0) {
            suchen(k);
        }
        bauen();
    }

    /** Zu wenig Bilder pro Sekunde: Detail-Weite kleiner. Laeuft es laenger gut: langsam wieder groesser. */
    private void anpassen(Minecraft mc) {
        if (tick % 20 != 0 || mc.gui.screen() != null) {
            return;
        }
        int fps = mc.getFps();
        langsam = fps < 40 ? langsam + 1 : 0;
        schnell = fps >= 55 ? schnell + 1 : 0;
        if (langsam >= 5 && weite > 16) {
            deckel = weite - 16;
            deckelBis = tick + 20 * 180; // drei Minuten nicht wieder hoeher, sonst schaukelt es
            weite -= 16;
            langsam = 0;
        } else if (schnell >= 20 && weite < gewuenscht && (tick > deckelBis || weite + 16 <= deckel)) {
            weite += 16;
            schnell = 0;
        }
    }

    private static double abstand2(long s, Vec3 auge) {
        double x = SectionPos.x(s) * 16 + 8 - auge.x;
        double y = SectionPos.y(s) * 16 + 8 - auge.y;
        double z = SectionPos.z(s) * 16 + 8 - auge.z;
        return x * x + y * y + z * z;
    }

    private void suchen(Entity k) {
        Vec3 auge = k.getEyePosition();
        Vec3 blick = k.getViewVector(1);
        int sx = SectionPos.blockToSectionCoord(auge.x);
        int sy = SectionPos.blockToSectionCoord(auge.y);
        int sz = SectionPos.blockToSectionCoord(auge.z);
        int r = weite / 16 + 1;
        double rein = (weite + 8.0) * (weite + 8.0);
        double raus = (weite + 28.0) * (weite + 28.0);

        dazu.clear();
        for (int x = sx - r; x <= sx + r; x++) {
            for (int z = sz - r; z <= sz + r; z++) {
                if (!welt.hasChunk(x, z)) {
                    continue;
                }
                LevelChunk c = welt.getChunk(x, z);
                for (int y = Math.max(sy - r, welt.getMinSectionY()); y <= Math.min(sy + r, welt.getMaxSectionY()); y++) {
                    long s = SectionPos.asLong(x, y, z);
                    if (!DETAIL.contains(s) && abstand2(s, auge) <= rein
                            && !c.getSection(welt.getSectionIndexFromSectionY(y)).hasOnlyAir()) {
                        dazu.add(s);
                    }
                }
            }
        }
        // Reihenfolge: nah und im Blickfeld zuerst, hinter einem ganz zum Schluss
        dazu.sort(Comparator.comparingDouble(s -> {
            double d = Math.sqrt(abstand2(s, auge));
            double vorne = ((SectionPos.x(s) * 16 + 8 - auge.x) * blick.x + (SectionPos.y(s) * 16 + 8 - auge.y) * blick.y
                    + (SectionPos.z(s) * 16 + 8 - auge.z) * blick.z) / Math.max(1, d);
            return d + (d < 20 || vorne > 0.35 ? 0 : 1000);
        }));

        weg.clear();
        for (long s : DETAIL) {
            if (abstand2(s, auge) > raus) {
                weg.add(s);
            }
        }
    }

    private void bauen() {
        for (int i = 0; i < 3 && !dazu.isEmpty(); i++) {
            long s = dazu.removeFirst();
            DETAIL.add(s);
            neu(s);
        }
        for (int i = 0; i < 2 && !weg.isEmpty(); i++) {
            long s = weg.removeLast();
            DETAIL.remove(s);
            neu(s);
        }
    }

    private void neu(long s) {
        int x = SectionPos.x(s);
        int y = SectionPos.y(s);
        int z = SectionPos.z(s);
        if (welt.hasChunk(x, z)) {
            welt.setSectionRangeDirty(x, y, z, x, y, z);
        }
    }
}
