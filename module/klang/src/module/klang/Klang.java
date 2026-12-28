package module.klang;

import de.lademod.api.Kontext;
import de.lademod.api.Modul;
import de.lademod.api.Regler;
import de.lademod.api.Schalter;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Nur Geraeusche: Schritte als Sound-Pack, dazu Rascheln und Wind. Hoert nur der eigene Spieler. */
public final class Klang implements Modul {
    private static final String ORDNER = "Sound-Pack";
    private static final String ID = "file/" + ORDNER;
    /** Die losen Blaetter des Natur-Packs haben Kennungen unterhalb dieser Zahl. */
    private static final int BLATT_ID = -80_000_000;

    private final RandomSource zufall = RandomSource.create();
    private final Map<Integer, Integer> naechstes = new HashMap<>();
    private Regler lautstaerke;
    private Schalter schritte;
    private Schalter rascheln;
    private Schalter wind;
    private boolean schritteGeladen;
    private int zeit;
    private int bisWind = 200;

    @Override
    public void start(Kontext k) throws IOException {
        lautstaerke = k.regler("laut", "Rascheln und Wind, Lautstärke in %", 10, 200, 10, 100);
        schritte = k.schalter("schritte", "Neue Schritte", true);
        rascheln = k.schalter("rascheln", "Raschelndes Laub", true);
        wind = k.schalter("wind", "Wind in den Bäumen", true);
        k.jedenTick(this::tick);
        anwenden(k.mc());
    }

    private void tick(Minecraft mc) {
        if (schritte.an() != schritteGeladen && mc.gui.screen() == null && mc.gui.overlay() == null) {
            try {
                anwenden(mc);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        zeit++;
        if (zeit % 400 == 0) {
            naechstes.values().removeIf(t -> t < zeit);
        }
        if (rascheln.an() && zeit % 2 == 0) {
            rascheln(mc);
        }
        if (wind.an() && --bisWind <= 0) {
            wind(mc);
        }
    }

    private void rascheln(Minecraft mc) {
        List<Entity> blaetter = new ArrayList<>();
        List<Entity> laeufer = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e.getId() <= BLATT_ID) {
                blaetter.add(e);
            } else if (e instanceof LivingEntity && e.getId() >= 0 && !e.isSpectator() && e.distanceToSqr(mc.player) < 16 * 16) {
                double dx = e.getX() - e.xo;
                double dz = e.getZ() - e.zo;
                if (dx * dx + dz * dz > 0.0016 && naechstes.getOrDefault(e.getId(), 0) <= zeit) {
                    laeufer.add(e);
                }
            }
        }
        for (Entity e : laeufer) {
            int n = 0;
            for (Entity b : blaetter) {
                double dx = b.getX() - e.getX();
                double dz = b.getZ() - e.getZ();
                if (dx * dx + dz * dz < 0.8 && Math.abs(b.getY() - e.getY()) < 0.8) {
                    n++;
                }
            }
            BlockState s = mc.level.getBlockState(BlockPos.containing(e.getX(), e.getY() + 0.05, e.getZ()));
            if (s.is(Blocks.LEAF_LITTER)) {
                n += 4;
            } else if (s.is(Blocks.SHORT_GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN) || s.is(Blocks.LARGE_FERN)
                    || s.is(Blocks.BUSH) || s.is(Blocks.SWEET_BERRY_BUSH)) {
                n += 2;
            }
            if (n > 0) {
                naechstes.put(e.getId(), zeit + 6 + zufall.nextInt(5));
                spielen(mc, "natur.laub", SoundSource.BLOCKS, Math.min(0.7f, 0.2f + n * 0.08f), e.getX(), e.getY(), e.getZ());
            }
        }
    }

    /** Sucht ein paar zufaellige Stellen nach Blaettern ab; nur wo Baeume sind, gibt es Wind. */
    private void wind(Minecraft mc) {
        ClientLevel w = mc.level;
        BlockPos p = mc.player.blockPosition();
        for (int i = 0; i < 40; i++) {
            BlockPos o = p.offset(zufall.nextInt(21) - 10, zufall.nextInt(14) - 1, zufall.nextInt(21) - 10);
            if (w.getBlockState(o).is(BlockTags.LEAVES)) {
                spielen(mc, "natur.wind", SoundSource.AMBIENT, 0.35f, o.getX(), o.getY(), o.getZ());
                bisWind = 300 + zufall.nextInt(700);
                return;
            }
        }
        bisWind = 60;
    }

    private void spielen(Minecraft mc, String name, SoundSource art, float laut, double x, double y, double z) {
        mc.getSoundManager().play(new SimpleSoundInstance(
                SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(name)), art,
                (float) (laut * lautstaerke.wert() / 100), 0.85f + zufall.nextFloat() * 0.3f, zufall, x, y, z));
    }

    // ------------------------------------------------------------------ Sound-Pack

    private void anwenden(Minecraft mc) throws IOException {
        schritteGeladen = schritte.an();
        Path ziel = mc.getResourcePackDirectory().resolve(ORDNER);
        int format = SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES).major();
        boolean neu = schreiben(ziel.resolve("pack.mcmeta"), ("{\"pack\":{\"description\":\"Sound-Pack (Lade-Mod)\",\"min_format\":"
                + format + ",\"max_format\":" + format + "}}").getBytes(StandardCharsets.UTF_8));
        try (ZipInputStream zip = new ZipInputStream(Klang.class.getResourceAsStream("/klang.zip"))) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                Path d = ziel.resolve(e.getName());
                boolean da = schritteGeladen || !e.getName().contains("/step/");
                neu |= da ? schreiben(d, zip.readAllBytes()) : Files.deleteIfExists(d);
            }
        }
        PackRepository r = mc.getResourcePackRepository();
        boolean warAn = r.getSelectedIds().contains(ID);
        if (warAn && !neu) {
            return;
        }
        r.reload();
        if (!r.isAvailable(ID)) {
            throw new IOException("Minecraft erkennt das Sound-Pack nicht");
        }
        if (warAn) {
            mc.reloadResourcePacks();
            return;
        }
        List<String> liste = new ArrayList<>(r.getSelectedIds());
        liste.add(ID);
        r.setSelected(liste);
        mc.options.updateResourcePacks(r);
    }

    private static boolean schreiben(Path datei, byte[] daten) throws IOException {
        if (Files.exists(datei) && Arrays.equals(Files.readAllBytes(datei), daten)) {
            return false;
        }
        Files.createDirectories(datei.getParent());
        Files.write(datei, daten);
        return true;
    }

    @Override
    public void stopp(Kontext k) {
        Minecraft mc = k.mc();
        if (!mc.isRunning()) {
            return;
        }
        PackRepository r = mc.getResourcePackRepository();
        List<String> liste = new ArrayList<>(r.getSelectedIds());
        if (liste.remove(ID)) {
            r.setSelected(liste);
            mc.options.updateResourcePacks(r);
        }
    }
}
