package module.natur;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import org.joml.Vector3f;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Laesst natuerliche Bloecke am Rand ausgefranst ineinander uebergehen. Nur Anzeige. */
final class Uebergang {
    /** Reihenfolge wie in uebergang.py; die Zahl sagt, wer ueber wen waechst (gross ueber klein). */
    private static final int[] RANG = {100, 95, 90, 88, 86, 92, 91, 70, 75, 74, 62, 61, 60, 58, 56, 55, 54, 45, 40, 42, 43, 44, 38, 41, 39, 46, 47, 37};
    private static final int GRAS = 0;
    private static final int SCHNEE = 4;
    private static final int ERDE = 12;
    private static final int NETHERRACK = 17;
    /** Gebautes: bekommt nur oben etwas ab und waechst selbst nirgends hin. */
    private static final int GEBAUT = 1000;

    static volatile boolean an = false;
    /** Kleine Halme oben auf Grasbloecken. */
    static volatile boolean gras = false;
    /** Fluffiges Laub: ausgefranste Bueschel vor jeder freien Seite eines Blaetterblocks. */
    static volatile boolean laub = false;
    /** Azaleen-Baeumchen: bekommen kleinere Bueschel rund um die Krone. */
    private static final Map<Block, String> STRAUCH = new IdentityHashMap<>();
    private static final Map<Block, String> LAUB = new IdentityHashMap<>();
    private static final Map<Block, Integer> STOFF = new IdentityHashMap<>();
    private static volatile Material.Baked[][] bilder;

    private Uebergang() {
    }

    private static void stoffe() {
        for (String l : new String[]{"oak", "birch", "spruce", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "azalea",
                "pale_oak", "flowering_azalea"}) {
            BuiltInRegistries.BLOCK.getOptional(Identifier.withDefaultNamespace(l + "_leaves"))
                    .ifPresent(b -> LAUB.put(b, l + "_leaves_busch"));
        }
        String[] namen = {"grass_block", "moss_block", "podzol", "mycelium", "snow_block", "crimson_nylium", "warped_nylium",
                "gravel", "sand", "red_sand", "coarse_dirt", "rooted_dirt", "dirt", "mud", "clay", "soul_sand", "soul_soil",
                "netherrack", "stone", "andesite", "diorite", "granite", "deepslate", "tuff", "calcite", "blackstone", "basalt", "sandstone"};
        STRAUCH.put(Blocks.AZALEA, "azalea_leaves_busch");
        STRAUCH.put(Blocks.FLOWERING_AZALEA, "flowering_azalea_leaves_busch");
        for (int i = 0; i < namen.length; i++) {
            eintragen(namen[i], i);
        }
        for (String erz : new String[]{"coal", "iron", "copper", "gold", "redstone", "lapis", "diamond", "emerald"}) {
            eintragen(erz + "_ore", 18);
            eintragen("deepslate_" + erz + "_ore", 22);
        }
        eintragen("nether_gold_ore", NETHERRACK);
        eintragen("nether_quartz_ore", NETHERRACK);
        for (String g : new String[]{"cobblestone", "mossy_cobblestone", "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks",
                "cobbled_deepslate", "bricks", "smooth_stone", "polished_andesite", "polished_diorite", "polished_granite",
                "nether_bricks", "polished_blackstone_bricks", "deepslate_bricks", "deepslate_tiles", "mud_bricks"}) {
            eintragen(g, GEBAUT);
        }
    }

    private static void eintragen(String name, int stoff) {
        BuiltInRegistries.BLOCK.getOptional(Identifier.withDefaultNamespace(name)).ifPresent(b -> STOFF.put(b, stoff));
    }

    /** Einmal pro geladener Modul-Fassung. Nach dem Ausschalten macht der Zusatz nichts mehr. */
    static void anmelden() {
        stoffe();
        ModelLoadingPlugin.register(plugin -> {
            if (!an && !laub && !gras) {
                return;
            }
            bilder = null;
            plugin.modifyBlockModelAfterBake().register((modell, c) -> {
                boolean strauch = STRAUCH.containsKey(c.state().getBlock());
                String busch = strauch ? STRAUCH.get(c.state().getBlock()) : LAUB.get(c.state().getBlock());
                if (laub && busch != null) {
                    Material.Baked m = c.baker().materials().get(new Material(Identifier.withDefaultNamespace("block/" + busch)),
                            () -> "Natur-Pack");
                    return m.sprite().contents().name().getPath().contains("_busch") ? new LaubModell(modell, m, strauch) : modell;
                }
                if (!(an || gras && c.state().is(Blocks.GRASS_BLOCK)) || !STOFF.containsKey(c.state().getBlock())) {
                    return modell;
                }
                if (bilder == null) {
                    synchronized (Uebergang.class) {
                        if (bilder == null) {
                            Material.Baked[][] b = new Material.Baked[3][RANG.length];
                            for (int i = 0; i < 3; i++) {
                                b[2][i] = c.baker().materials().get(
                                        new Material(Identifier.withDefaultNamespace("block/natur_halme" + i)), () -> "Natur-Pack");
                            }
                            for (int i = 0; i < RANG.length; i++) {
                                b[0][i] = c.baker().materials().get(material("rand", i), () -> "Natur-Pack");
                                b[1][i] = c.baker().materials().get(material("ecke", i), () -> "Natur-Pack");
                            }
                            bilder = b;
                        }
                    }
                }
                boolean da = bilder[0][0].sprite().contents().name().getPath().contains("natur_rand");
                return da ? new Modell(modell, bilder, STOFF.get(c.state().getBlock())) : modell;
            });
        });
    }

    private static Material material(String art, int nr) {
        return new Material(Identifier.withDefaultNamespace("block/natur_" + art + "_" + nr));
    }

    /** Welcher Stoff ist auf dieser Seite des Blocks zu sehen? -1 = nichts Passendes. */
    private static int stoff(BlockState s, Direction seite) {
        Integer i = STOFF.get(s.getBlock());
        if (i == null) {
            return -1;
        }
        if (i == GRAS || i == 2 || i == 3 || i == 5 || i == 6) {
            if (seite != Direction.UP) {
                return i >= 5 ? NETHERRACK : ERDE;
            }
            if (i <= 3 && s.hasProperty(BlockStateProperties.SNOWY) && s.getValue(BlockStateProperties.SNOWY)) {
                return SCHNEE;
            }
        }
        return i;
    }

    private static final class LaubModell extends WrapperBlockStateModel {
        private final Material.Baked bild;
        private final boolean strauch;

        LaubModell(BlockStateModel m, Material.Baked bild, boolean strauch) {
            super(m);
            this.strauch = strauch;
            this.bild = bild;
        }

        @Override
        public Object createGeometryKey(BlockAndTintGetter welt, BlockPos pos, BlockState s, RandomSource z) {
            return null;
        }

        @Override
        public void emitQuads(QuadEmitter q, BlockAndTintGetter welt, BlockPos pos, BlockState s, RandomSource z,
                              Predicate<Direction> verdeckt) {
            if (!laub) {
                super.emitQuads(q, welt, pos, s, z, verdeckt);
                return;
            }
            if (strauch) {
                super.emitQuads(q, welt, pos, s, z, verdeckt);
                if (Naehe.nah(pos)) {
                    RandomSource w = RandomSource.create(pos.asLong() * 31 + 7);
                    for (Direction d : Direction.values()) {
                        if (d != Direction.DOWN) {
                            bueschel(q, d, w, d == Direction.UP ? 0.03f : -0.02f);
                        }
                    }
                }
                return;
            }
            // Flaechen tief im Inneren der Krone sieht niemand: weglassen
            super.emitQuads(q, welt, pos, s, z, d -> verdeckt.test(d) || d != null
                    && LAUB.containsKey(welt.getBlockState(pos.relative(d)).getBlock())
                    && LAUB.containsKey(welt.getBlockState(pos.relative(d, 2)).getBlock()));
            if (!Naehe.nah(pos)) {
                return;
            }
            RandomSource w = RandomSource.create(pos.asLong() * 31 + 7);
            for (Direction d : Direction.values()) {
                BlockState n = welt.getBlockState(pos.relative(d));
                if (n.isSolidRender() || LAUB.containsKey(n.getBlock())) {
                    continue;
                }
                bueschel(q, d, w, 0.05f);
                bueschel(q, d, w, 0.17f);
            }
        }

        /** Eine schraege, zufaellig gedrehte Flaeche, groesser als der Block, damit man die Kanten nicht mehr sieht. */
        private void bueschel(QuadEmitter q, Direction d, RandomSource w, float vor) {
            Vector3f n = new Vector3f(d.getStepX(), d.getStepY(), d.getStepZ());
            Vector3f u = d.getAxis() == Direction.Axis.Y ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
            u.rotateAxis(w.nextFloat() * (float) (Math.PI * 2), n.x, n.y, n.z);
            Vector3f v = new Vector3f(n).cross(u); // u x v = n, also von aussen gesehen gegen den Uhrzeiger
            Vector3f m = new Vector3f(0.5f, 0.5f, 0.5f).add(new Vector3f(n).mul(0.5f + vor))
                    .add(new Vector3f(u).mul((w.nextFloat() - 0.5f) * 0.3f)).add(new Vector3f(v).mul((w.nextFloat() - 0.5f) * 0.3f));
            float ku = (w.nextFloat() - 0.5f) * 0.5f;
            float kv = (w.nextFloat() - 0.5f) * 0.5f;
            float halb = 0.68f + w.nextFloat() * 0.14f;
            if (strauch) {
                halb = 0.5f;
                if (d != Direction.UP) {
                    m.y += 0.16f;
                    halb = 0.4f;
                }
            }
            for (int i = 0; i < 4; i++) {
                float a = i == 1 || i == 2 ? halb : -halb;
                float b = i >= 2 ? halb : -halb;
                Vector3f p = new Vector3f(m).add(new Vector3f(u).mul(a)).add(new Vector3f(v).mul(b)).add(new Vector3f(n).mul(a * ku + b * kv));
                q.pos(i, p.x, p.y, p.z);
                q.uv(i, a > 0 ? 1 : 0, b > 0 ? 0 : 1);
                q.color(i, -1);
            }
            q.cullFace(strauch ? null : d);
            q.nominalFace(d);
            q.shadeDirectionOverride(d);
            q.ambientOcclusion(TriState.FALSE);
            q.tintIndex(0);
            q.materialBake(bild, MutableQuadView.BAKE_NORMALIZED);
            q.emit();
        }
    }

    private static final class Modell extends WrapperBlockStateModel {
        private final Material.Baked[][] bilder;
        private final boolean gebaut;

        Modell(BlockStateModel m, Material.Baked[][] bilder, int stoff) {
            super(m);
            this.bilder = bilder;
            this.gebaut = stoff == GEBAUT;
        }

        @Override
        public Object createGeometryKey(BlockAndTintGetter welt, BlockPos pos, BlockState s, RandomSource z) {
            return null; // haengt von den Nachbarn ab
        }

        @Override
        public void emitQuads(QuadEmitter q, BlockAndTintGetter welt, BlockPos pos, BlockState s, RandomSource z,
                              Predicate<Direction> verdeckt) {
            super.emitQuads(q, welt, pos, s, z, verdeckt);
            if (!Naehe.nah(pos)) {
                return;
            }
            if (gras && s.is(Blocks.GRASS_BLOCK) && stoff(s, Direction.UP) == GRAS) {
                halme(q, welt, pos);
            }
            if (!an) {
                return;
            }
            for (Direction seite : Direction.values()) {
                if ((gebaut && seite != Direction.UP) || verdeckt.test(seite)
                        || welt.getBlockState(pos.relative(seite)).isSolidRender()) {
                    continue;
                }
                seite(q, welt, pos, s, seite);
            }
        }

        /** Zwei gekreuzte Flaechen mit Halmen, zufaellig gedreht. Jeder vierte Block bleibt frei. */
        private void halme(QuadEmitter q, BlockAndTintGetter welt, BlockPos pos) {
            BlockState oben = welt.getBlockState(pos.above());
            RandomSource w = RandomSource.create(pos.asLong() * 17 + 3);
            if (w.nextInt(4) == 0 || oben.isSolidRender() || oben.is(Blocks.SNOW) || !oben.getFluidState().isEmpty()) {
                return;
            }
            Material.Baked bild = bilder[2][w.nextInt(3)];
            double dreh = w.nextFloat() * Math.PI;
            for (int f = 0; f < 2; f++) {
                float dx = (float) Math.cos(dreh + f * Math.PI / 2) * 0.68f;
                float dz = (float) Math.sin(dreh + f * Math.PI / 2) * 0.68f;
                for (int rueck = 0; rueck < 2; rueck++) {
                    float r = rueck == 0 ? 1 : -1;
                    for (int i = 0; i < 4; i++) {
                        boolean hoch = i == 0 || i == 3;
                        float seite = i < 2 ? -r : r;
                        q.pos(i, 0.5f + dx * seite, hoch ? 1.5f : 1f, 0.5f + dz * seite);
                        q.uv(i, seite < 0 ? 0 : 1, hoch ? 0.5f : 1);
                        q.color(i, -1);
                    }
                    q.cullFace(Direction.UP);
                    q.nominalFace(Direction.UP);
                    q.shadeDirectionOverride(Direction.UP);
                    q.ambientOcclusion(TriState.FALSE);
                    q.tintIndex(0);
                    q.materialBake(bild, MutableQuadView.BAKE_NORMALIZED);
                    q.emit();
                }
            }
        }

        private void seite(QuadEmitter q, BlockAndTintGetter welt, BlockPos pos, BlockState s, Direction seite) {
            int ich = stoff(s, seite);
            int rang = ich == GEBAUT || ich < 0 ? 0 : RANG[ich];
            // Vier Richtungen im Kreis um die Seite herum
            Direction a = seite.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
            Direction b = seite.getAxis() == Direction.Axis.Y ? Direction.WEST : seite.getClockWise();
            Direction[] um = {a, b, a.getOpposite(), b.getOpposite()};
            int[] neben = new int[4];
            for (int i = 0; i < 4; i++) {
                neben[i] = hoeher(welt, pos.relative(um[i]), seite, rang);
            }
            // Niedrige zuerst, damit der hoechste Stoff oben liegt
            long[] liste = new long[8];
            int n = 0;
            for (int i = 0; i < 4; i++) {
                if (neben[i] >= 0) {
                    liste[n++] = (long) RANG[neben[i]] << 16 | neben[i] << 8 | i;
                }
                int j = (i + 1) % 4;
                int ecke = hoeher(welt, pos.relative(um[i]).relative(um[j]), seite, rang);
                if (ecke >= 0 && ecke != neben[i] && ecke != neben[j]) {
                    liste[n++] = (long) RANG[ecke] << 16 | ecke << 8 | 4 | i;
                }
            }
            Arrays.sort(liste, 0, n);
            for (int k = 0; k < n; k++) {
                int stoff = (int) (liste[k] >> 8 & 255);
                boolean ecke = (liste[k] & 4) != 0;
                int i = (int) (liste[k] & 3);
                flaeche(q, seite, um[i], um[(i + 1) % 4], bilder[ecke ? 1 : 0][stoff],
                        stoff == GRAS ? 0xFF000000 | BiomeColors.getAverageGrassColor(welt, pos) : -1);
            }
        }

        /** Stoff des Nachbarn, wenn er ueber diesen Block waechst und dort auch zu sehen ist, sonst -1. */
        private static int hoeher(BlockAndTintGetter welt, BlockPos p, Direction seite, int rang) {
            int n = stoff(welt.getBlockState(p), seite);
            if (n < 0 || n == GEBAUT || RANG[n] <= rang || welt.getBlockState(p.relative(seite)).isSolidRender()) {
                return -1;
            }
            return n;
        }

        /** Bild so drehen, dass sein oberer Rand (bzw. seine Ecke links oben) am Nachbarn liegt. */
        private static void flaeche(QuadEmitter q, Direction seite, Direction hin, Direction quer, Material.Baked bild, int farbe) {
            q.square(seite, 0, 0, 1, 1, 0);
            for (int i = 0; i < 4; i++) {
                float x = q.x(i) - 0.5f;
                float y = q.y(i) - 0.5f;
                float z = q.z(i) - 0.5f;
                float v = 0.5f - (x * hin.getStepX() + y * hin.getStepY() + z * hin.getStepZ());
                float u = 0.5f - (x * quer.getStepX() + y * quer.getStepY() + z * quer.getStepZ());
                q.uv(i, u, v);
                q.color(i, farbe);
            }
            q.materialBake(bild, MutableQuadView.BAKE_NORMALIZED);
            q.emit();
        }
    }
}
