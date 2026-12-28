package module.natur;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/** Streut loses Laub unter Baeume in der Naehe und laesst es von allem wegschieben, was darueber laeuft. */
final class Laub {
    private static final int WEITE = 24;

    private final List<Blatt> blaetter = new ArrayList<>();
    private final RandomSource zufall = RandomSource.create();
    private ClientLevel welt;
    private int naechsteId = -80_000_000;

    void tick(Minecraft mc, boolean an, int hoechstens) {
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
            if (dx * dx + dz * dz > (WEITE + 6) * (WEITE + 6) || Math.abs(b.getY() - mc.player.getY()) > 40) {
                welt.removeEntity(b.getId(), Entity.RemovalReason.DISCARDED);
                return true;
            }
            return false;
        });
        while (blaetter.size() > hoechstens) {
            welt.removeEntity(blaetter.removeLast().getId(), Entity.RemovalReason.DISCARDED);
        }
        for (int i = 0; i < 12 && blaetter.size() < hoechstens; i++) {
            streuen(px, pz);
        }
        schieben();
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
        double y = zufall.nextInt(6) == 0 ? unterKrone - 0.3 : p.getY() + 1;
        Blatt b = new Blatt(welt, naechsteId--, sorte, x, y, z);
        welt.addEntity(b);
        blaetter.add(b);
    }

    private void schieben() {
        for (Entity e : welt.entitiesForRendering()) {
            if (!(e instanceof LivingEntity) || e.isSpectator() || e.getId() < 0) {
                continue;
            }
            double lx = e.getX() - e.xo;
            double lz = e.getZ() - e.zo;
            double tempo = Math.sqrt(lx * lx + lz * lz);
            if (tempo < 0.02 || tempo > 3) {
                continue;
            }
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
                b.schubsen(lx * 0.45 + dx / d * k, 0.03 + Math.min(tempo, 0.5) * (0.2 + zufall.nextFloat() * 0.35), lz * 0.45 + dz / d * k);
            }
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
