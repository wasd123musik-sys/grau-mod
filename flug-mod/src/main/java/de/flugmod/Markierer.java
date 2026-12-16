package de.flugmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Kisten-ESP (rote Rahmen) und Erz-X-Ray (farbige Rahmen) in geladenen Chunks.
 * Gezeichnet wird mit Minecraft-Gizmos "immer obendrauf", also durch Waende sichtbar.
 */
public final class Markierer {
    private static final int KISTEN_FARBE = 0xFFFF2020;
    private static final int ERZ_RADIUS_CHUNKS = 4;
    private static final int MAX_ERZE = 2500;
    private static final int CHUNKS_PRO_TICK = 3;

    private record Erz(BlockPos pos, int farbe) {
    }

    private static final List<BlockPos> kisten = new ArrayList<>();
    private static final Map<Long, List<Erz>> erzeProChunk = new HashMap<>();
    private static int tickZaehler = 0;
    private static int scanIndex = 0;
    private static ClientLevel letzteWelt = null;

    private Markierer() {
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        if (p == null || level == null || level != letzteWelt) {
            kisten.clear();
            erzeProChunk.clear();
            letzteWelt = level;
            if (p == null || level == null) {
                return;
            }
        }
        boolean darf = Erlaubnis.darf(mc);
        boolean kistenAn = Einstellungen.kistenEsp && darf;
        boolean erzeAn = Einstellungen.erzXray && darf;
        tickZaehler++;

        int pcx = p.blockPosition().getX() >> 4;
        int pcz = p.blockPosition().getZ() >> 4;

        if (!kistenAn) {
            kisten.clear();
        } else if (tickZaehler % 10 == 0) {
            kistenSuchen(mc, level, pcx, pcz);
        }

        if (!erzeAn) {
            erzeProChunk.clear();
        } else {
            erzeSuchen(level, pcx, pcz);
        }

        if (kisten.isEmpty() && erzeProChunk.isEmpty()) {
            return;
        }
        zeichnen(mc, p);
    }

    private static void kistenSuchen(Minecraft mc, ClientLevel level, int pcx, int pcz) {
        kisten.clear();
        int r = Math.max(2, mc.options.getEffectiveRenderDistance());
        for (int cx = pcx - r; cx <= pcx + r; cx++) {
            for (int cz = pcz - r; cz <= pcz + r; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof ChestBlockEntity || be instanceof EnderChestBlockEntity) {
                        kisten.add(be.getBlockPos());
                    }
                }
            }
        }
    }

    private static long schluessel(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    private static void erzeSuchen(ClientLevel level, int pcx, int pcz) {
        int r = ERZ_RADIUS_CHUNKS;
        int seite = 2 * r + 1;
        int anzahl = seite * seite;

        // Chunks ausserhalb des Radius vergessen
        Iterator<Map.Entry<Long, List<Erz>>> it = erzeProChunk.entrySet().iterator();
        while (it.hasNext()) {
            long k = it.next().getKey();
            int cx = (int) (k >> 32);
            int cz = (int) k;
            if (Math.abs(cx - pcx) > r || Math.abs(cz - pcz) > r) {
                it.remove();
            }
        }

        // Jeden Tick ein paar Chunks (neu) durchsuchen, reihum
        for (int n = 0; n < CHUNKS_PRO_TICK; n++) {
            scanIndex = (scanIndex + 1) % anzahl;
            int cx = pcx - r + scanIndex % seite;
            int cz = pcz - r + scanIndex / seite;
            if (!level.hasChunk(cx, cz)) {
                erzeProChunk.remove(schluessel(cx, cz));
                continue;
            }
            erzeProChunk.put(schluessel(cx, cz), chunkDurchsuchen(level.getChunk(cx, cz), cx, cz));
        }
    }

    private static List<Erz> chunkDurchsuchen(LevelChunk chunk, int cx, int cz) {
        List<Erz> liste = new ArrayList<>();
        LevelChunkSection[] abschnitte = chunk.getSections();
        int minY = chunk.getMinY();
        for (int i = 0; i < abschnitte.length; i++) {
            LevelChunkSection s = abschnitte[i];
            if (s == null || s.hasOnlyAir() || !s.maybeHas(st -> erzFarbe(st) != 0)) {
                continue;
            }
            int basisY = minY + i * 16;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int farbe = erzFarbe(s.getBlockState(x, y, z));
                        if (farbe != 0) {
                            liste.add(new Erz(new BlockPos(cx * 16 + x, basisY + y, cz * 16 + z), farbe));
                        }
                    }
                }
            }
        }
        return liste;
    }

    /** 0 = kein Erz, sonst Farbe (ARGB). */
    private static int erzFarbe(BlockState st) {
        if (st.isAir()) {
            return 0;
        }
        if (st.is(BlockItemTags.DIAMOND_ORES.block())) return 0xFF33FFFF;
        if (st.is(Blocks.ANCIENT_DEBRIS)) return 0xFFB0703C;
        if (st.is(BlockItemTags.EMERALD_ORES.block())) return 0xFF22FF55;
        if (st.is(BlockItemTags.GOLD_ORES.block())) return 0xFFFFD700;
        if (st.is(BlockItemTags.REDSTONE_ORES.block())) return 0xFFFF3030;
        if (st.is(BlockItemTags.LAPIS_ORES.block())) return 0xFF3355FF;
        if (st.is(BlockItemTags.IRON_ORES.block())) return 0xFFE0B090;
        if (st.is(BlockItemTags.COPPER_ORES.block())) return 0xFFE07A50;
        if (st.is(Blocks.NETHER_QUARTZ_ORE)) return 0xFFFFFFFF;
        if (st.is(BlockItemTags.COAL_ORES.block())) return 0xFF707070;
        return 0;
    }

    private static void zeichnen(Minecraft mc, LocalPlayer p) {
        try (Gizmos.TemporaryCollection ignored = mc.collectPerTickGizmos()) {
            GizmoStyle kistenStil = GizmoStyle.stroke(KISTEN_FARBE);
            for (BlockPos pos : kisten) {
                Gizmos.cuboid(pos, kistenStil).setAlwaysOnTop();
            }
            if (!erzeProChunk.isEmpty()) {
                List<Erz> alle = new ArrayList<>();
                for (List<Erz> l : erzeProChunk.values()) {
                    alle.addAll(l);
                }
                if (alle.size() > MAX_ERZE) {
                    BlockPos hier = p.blockPosition();
                    alle.sort((a, b) -> Double.compare(a.pos().distSqr(hier), b.pos().distSqr(hier)));
                    alle = alle.subList(0, MAX_ERZE);
                }
                for (Erz e : alle) {
                    Gizmos.cuboid(e.pos(), GizmoStyle.stroke(e.farbe())).setAlwaysOnTop();
                }
            }
        }
    }
}
