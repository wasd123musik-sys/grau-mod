package module.natur;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Streut loses Laub unter Baeume in der Naehe und laesst es von allem wegschieben, was darueber laeuft. */
final class Laub {
    private static final int WEITE = 24;

    private final List<Blatt> blaetter = new ArrayList<>();
    private final RandomSource zufall = RandomSource.create();
    private ClientLevel welt;
    private Vec3 wo = Vec3.ZERO;
    /** Laubstellen, die gerade erst aufgewirbelt wurden (Ort -> frueheste naechste Zeit). */
    private final Map<Long, Integer> aufgewirbelt = new HashMap<>();
    private int zeit;
    private int stille;
    private final List<Blatt> neue = new ArrayList<>();
    private int bisWind = 200;
    private int naechsteId = -80_000_000;

    private static SoundEvent klang(String name) {
        return SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(name));
    }

    /** Ab und zu streicht Wind durch die Blaetter in der Naehe. */
    void wind(Minecraft mc) {
        if (blaetter.size() < 12 || mc.isPaused() || --bisWind > 0) {
            return;
        }
        bisWind = 300 + zufall.nextInt(700);
        Blatt b = blaetter.get(zufall.nextInt(blaetter.size()));
        mc.getSoundManager().play(new SimpleSoundInstance(klang("natur.wind"), SoundSource.AMBIENT, 0.35f,
                0.85f + zufall.nextFloat() * 0.3f, zufall, b.getX(), b.getY() + 4, b.getZ()));
    }

    void tick(Minecraft mc, boolean an, int hoechstens, boolean toene) {
        if (mc.level != welt) {
            blaetter.clear();
            welt = mc.level;
        }
        if (welt == null || mc.player == null) {
            return;
        }
        if (!an) {
            weg();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        double px = mc.player.getX();
        double pz = mc.player.getZ();
        blaetter.removeIf(b -> {
            double dx = b.getX() - px;
            double dz = b.getZ() - pz;
            if (b.isRemoved()) {
                return true;
            }
            if (b.vergangen() || dx * dx + dz * dz > (WEITE + 6) * (WEITE + 6) || Math.abs(b.getY() - mc.player.getY()) > 40) {
                welt.removeEntity(b.getId(), Entity.RemovalReason.DISCARDED);
                return true;
            }
            return false;
        });
        // Aufgewirbelte duerfen kurz zusaetzlich da sein
        while (blaetter.size() > hoechstens + 60) {
            welt.removeEntity(blaetter.removeLast().getId(), Entity.RemovalReason.DISCARDED);
        }
        for (int i = 0; i < 12 && blaetter.size() < hoechstens; i++) {
            streuen(px, pz);
        }
        zeit++;
        if (zeit % 200 == 0) {
            aufgewirbelt.values().removeIf(t -> t < zeit);
        }
        stille--;
        int n = schieben();
        if (toene && n > 0 && stille <= 0) {
            stille = 5 + zufall.nextInt(4);
            mc.getSoundManager().play(new SimpleSoundInstance(klang("natur.laub"), SoundSource.BLOCKS,
                    Math.min(0.75f, 0.22f + n * 0.09f), 0.85f + zufall.nextFloat() * 0.35f, zufall, wo.x, wo.y, wo.z));
        }
        if (toene) {
            wind(mc);
        }
    }

    private void streuen(double px, double pz) {
        double x = px + (zufall.nextFloat() * 2 - 1) * WEITE;
        double z = pz + (zufall.nextFloat() * 2 - 1) * WEITE;
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        if (!welt.hasChunk(bx >> 4, bz >> 4)) {
            return;
        }
        int oben = welt.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(bx, oben, bz);
        BlockState krone = welt.getBlockState(p);
        if (!krone.is(BlockTags.LEAVES)) {
            return;
        }
        int unterKrone = oben;
        for (int i = 0; i < 40; i++) {
            BlockState b = welt.getBlockState(p);
            if (b.is(BlockTags.LEAVES)) {
                unterKrone = p.getY();
            } else if (!b.getFluidState().isEmpty() || !b.getCollisionShape(welt, p).isEmpty()) {
                break;
            }
            p.move(0, -1, 0);
        }
        BlockState boden = welt.getBlockState(p);
        if (boden.isAir() || boden.is(BlockTags.LOGS) || boden.is(BlockTags.LEAVES)) {
            return;
        }
        int sorte;
        if (krone.is(Blocks.CHERRY_LEAVES)) {
            sorte = 5;
        } else {
            float w = zufall.nextFloat();
            sorte = w < 0.34f ? 0 : w < 0.54f ? 1 : w < 0.7f ? 2 : w < 0.8f ? 3 : 4;
        }
        // Die meisten liegen schon, ein paar segeln gerade vom Baum
        boolean faellt = sorte == 5 ? zufall.nextInt(4) != 0 : zufall.nextInt(6) == 0;
        double y = faellt ? unterKrone - 0.3 : p.getY() + 1;
        Blatt b = new Blatt(welt, naechsteId--, sorte, x, y, z);
        welt.addEntity(b);
        blaetter.add(b);
    }

    /** Gibt zurueck, wie viele Blaetter gerade angestossen wurden. */
    private int schieben() {
        int n = 0;
        neue.clear();
        List<Entity> alle = new ArrayList<>(); // Kopie, weil unterwegs Blaetter dazukommen
        welt.entitiesForRendering().forEach(alle::add);
        for (Entity e : alle) {
            if (!(e instanceof LivingEntity) || e.isSpectator() || e.getId() < 0) {
                continue;
            }
            double lx = e.getX() - e.xo;
            double lz = e.getZ() - e.zo;
            double tempo = Math.sqrt(lx * lx + lz * lz);
            if (tempo < 0.02 || tempo > 3) {
                continue;
            }
            aufwirbeln(e, lx, lz);
            double r = e.getBbWidth() / 2 + 0.35;
            for (Blatt b : blaetter) {
                double dx = b.getX() - e.getX();
                double dz = b.getZ() - e.getZ();
                double dy = b.getY() - e.getY();
                double d2 = dx * dx + dz * dz;
                if (d2 > r * r || dy < -0.4 || dy > 1) {
                    continue;
                }
                double d = Math.max(0.05, Math.sqrt(d2));
                double k = Math.min(tempo, 0.5) * (0.35 + zufall.nextFloat() * 0.35);
                n++;
                wo = b.position();
                b.schubsen(lx * 0.45 + dx / d * k, 0.03 + Math.min(tempo, 0.5) * (0.2 + zufall.nextFloat() * 0.35), lz * 0.45 + dz / d * k);
            }
        }
        if (!neue.isEmpty()) {
            blaetter.addAll(neue);
            n += neue.size();
            wo = neue.getFirst().position();
        }
        return n;
    }

    /** Laeuft jemand durch Laub am Boden, fliegen ein paar zusaetzliche Blaetter hoch. Der echte Block bleibt. */
    private void aufwirbeln(Entity e, double lx, double lz) {
        BlockPos p = BlockPos.containing(e.getX(), e.getY() + 0.05, e.getZ());
        if (!welt.getBlockState(p).is(Blocks.LEAF_LITTER) || aufgewirbelt.getOrDefault(p.asLong(), 0) > zeit) {
            return;
        }
        aufgewirbelt.put(p.asLong(), zeit + 50 + zufall.nextInt(40));
        int n = 3 + zufall.nextInt(3);
        for (int i = 0; i < n; i++) {
            float w = zufall.nextFloat();
            int sorte = w < 0.6f ? 4 : w < 0.85f ? 2 : 1;
            Blatt b = new Blatt(welt, naechsteId--, sorte, e.getX() + lx * 2 + (zufall.nextFloat() - 0.5) * 0.7,
                    p.getY() + 0.03, e.getZ() + lz * 2 + (zufall.nextFloat() - 0.5) * 0.7).alsWirbel();
            b.schubsen(lx * 0.6 + (zufall.nextFloat() - 0.5) * 0.12, 0.08 + zufall.nextFloat() * 0.12,
                    lz * 0.6 + (zufall.nextFloat() - 0.5) * 0.12);
            welt.addEntity(b);
            neue.add(b);
        }
    }

    void weg() {
        if (welt != null) {
            for (Blatt b : blaetter) {
                welt.removeEntity(b.getId(), Entity.RemovalReason.DISCARDED);
            }
        }
        blaetter.clear();
    }
}
