package module.natur;

/** Macht aus einer kleinen Block-Textur eine vierfach schaerfere: Kanten glaetten, Tiefe, Materialmuster. */
final class Maler {
    static final int FAKTOR = 4;

    private static final java.util.regex.Pattern PFLANZE = java.util.regex.Pattern.compile("poppy|dandelion|orchid|allium|bluet|tulip"
            + "|daisy|cornflower|lily|rose|sunflower|lilac|peony|sapling|mushroom|fungus|roots|fern|grass|bush|coral|kelp|wheat"
            + "|carrots|potatoes|beetroots|crop|cobweb|vine|fire|petals|wildflowers|sprouts|propagule|torchflower|eyeblossom");

    private Maler() {
    }

    /** Bild als ARGB, Zeile fuer Zeile. */
    static int[] malen(int[] q, int b, int h, String name) {
        boolean voll = true;
        for (int p : q) {
            if (p >>> 24 != 255) {
                voll = false;
                break;
            }
        }
        boolean kachel = voll && b == h;
        int[] z = q;
        for (int i = 0, w = b, y = h; i < 2; i++, w *= 2, y *= 2) {
            z = verdoppeln(z, w, y, kachel);
        }
        // Nur Pflanzen und Symbole duerfen runde Umrisse bekommen. Bei Truhen, Betten, Ruestung und Bauteilen
        // liegen die Kanten genau aneinander, runde Ecken waeren dort Loecher.
        if (!voll && !name.startsWith("item_") && !PFLANZE.matcher(name).find()) {
            for (int y = 0; y < h * FAKTOR; y++) {
                for (int x = 0; x < b * FAKTOR; x++) {
                    int alt = q[y / FAKTOR * b + x / FAKTOR];
                    int p = y * b * FAKTOR + x;
                    if ((z[p] >>> 24) != (alt >>> 24)) {
                        z[p] = alt;
                    }
                }
            }
        }
        return veredeln(z, b * FAKTOR, h * FAKTOR, kachel, name);
    }

    private static int i(int v, int n, boolean kachel) {
        return kachel ? Math.floorMod(v, n) : Math.max(0, Math.min(n - 1, v));
    }

    private static boolean gleich(int a, int b) {
        if (a == b) {
            return true;
        }
        if (Math.abs((a >>> 24) - (b >>> 24)) > 20) {
            return false;
        }
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255))
                + Math.abs((a & 255) - (b & 255)) < 18;
    }

    /** Scale2x: rundet Treppenkanten, ohne zu verwischen. */
    private static int[] verdoppeln(int[] q, int b, int h, boolean k) {
        int[] z = new int[b * h * 4];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < b; x++) {
                int e = q[y * b + x];
                int o = q[i(y - 1, h, k) * b + x];
                int u = q[i(y + 1, h, k) * b + x];
                int l = q[y * b + i(x - 1, b, k)];
                int r = q[y * b + i(x + 1, b, k)];
                int e0 = e;
                int e1 = e;
                int e2 = e;
                int e3 = e;
                if (!gleich(o, u) && !gleich(l, r)) {
                    e0 = gleich(l, o) ? l : e;
                    e1 = gleich(o, r) ? r : e;
                    e2 = gleich(l, u) ? l : e;
                    e3 = gleich(u, r) ? r : e;
                }
                int p = y * 2 * b * 2 + x * 2;
                z[p] = e0;
                z[p + 1] = e1;
                z[p + b * 2] = e2;
                z[p + b * 2 + 1] = e3;
            }
        }
        return z;
    }

    private static int[] veredeln(int[] q, int b, int h, boolean k, String n) {
        float[][] f = new float[3][b * h];
        float[] hoehe = new float[b * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < b; x++) {
                int p = y * b + x;
                if (q[p] >>> 24 == 0) {
                    continue;
                }
                // Weich mischen, aber nur mit sichtbaren Nachbarn (sonst dunkle Raender)
                float g = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int c = q[i(y + dy, h, k) * b + i(x + dx, b, k)];
                        if (c >>> 24 == 0) {
                            continue;
                        }
                        float w = (dx == 0 ? 4 : 1) * (dy == 0 ? 4 : 1);
                        f[0][p] += (c >> 16 & 255) * w;
                        f[1][p] += (c >> 8 & 255) * w;
                        f[2][p] += (c & 255) * w;
                        g += w;
                    }
                }
                for (float[] v : f) {
                    v[p] /= g;
                }
                hoehe[p] = (f[0][p] * 0.3f + f[1][p] * 0.59f + f[2][p] * 0.11f) / 255f;
            }
        }
        boolean glatt = n.contains("glass") || n.startsWith("destroy") || n.contains("portal") || n.contains("fire")
                || n.contains("lava") || n.contains("redstone_dust") || n.contains("debug") || n.contains("light");
        boolean metall = n.matches("(iron|gold|diamond|emerald|netherite|lapis|copper|.*_copper|quartz|smooth_quartz)(_block|_grate|_bulb)?.*");
        boolean wolle = n.contains("wool") || n.contains("carpet") || n.contains("bed");
        boolean holz = n.contains("planks") || n.contains("door") || n.contains("barrel") || n.contains("chest")
                || n.contains("bookshelf") || n.contains("sign") || n.contains("table") || n.contains("lectern") || n.contains("beehive");
        boolean rinde = n.contains("log") || n.contains("stem") || n.contains("bamboo") || n.contains("hay");
        boolean ausruestung = n.startsWith("equipment_") || n.startsWith("item_");
        boolean leder = ausruestung && (n.contains("leather") || n.contains("wolf") || n.contains("elytra") || n.contains("bow"));
        boolean kette = ausruestung && n.contains("chainmail");
        int saat = n.hashCode();
        float tiefe = glatt ? 0 : metall ? 0.5f : 0.95f;
        float korn = glatt ? 0 : metall ? 0.035f : k ? 0.13f : 0.07f;
        int[] z = new int[b * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < b; x++) {
                int p = y * b + x;
                int a = q[p] >>> 24;
                if (a == 0) {
                    z[p] = q[p];
                    continue;
                }
                float licht = 1;
                int ol = i(y - 1, h, k) * b + i(x - 1, b, k);
                if (q[ol] >>> 24 != 0) {
                    licht += Math.max(-0.26f, Math.min(0.26f, (hoehe[p] - hoehe[ol]) * tiefe));
                }
                float m;
                if (wolle) {
                    m = rauschen(x, y, b, h, 8, 8, saat) * 0.6f + rauschen(x, y, b, h, 3, 3, saat + 1) * 0.4f;
                } else if (holz) {
                    m = rauschen(x, y, b, h, 16, 2, saat) + rauschen(x, y, b, h, 8, 1, saat + 1) * 0.5f;
                } else if (rinde) {
                    m = rauschen(x, y, b, h, 2, 16, saat) + rauschen(x, y, b, h, 1, 8, saat + 1) * 0.5f;
                } else {
                    m = rauschen(x, y, b, h, 8, 8, saat) * 0.6f + rauschen(x, y, b, h, 4, 4, saat + 1) * 0.6f
                            + rauschen(x, y, b, h, 2, 2, saat + 2) * 0.5f;
                }
                float glanz = 0;
                if (ausruestung) {
                    // Kanten: oben links hell, unten rechts dunkel, damit jedes Teil dick wirkt
                    int ur = Math.min(h - 1, y + 1) * b + Math.min(b - 1, x + 1);
                    float kante = (hoehe[p] - hoehe[ol]) * 1.5f + (hoehe[p] - hoehe[ur]) * 0.4f;
                    licht += Math.max(-0.3f, Math.min(0.34f, kante));
                    if (leder) {
                        licht += rauschen(x, y, b, h, 3, 3, saat) * 0.10f + rauschen(x, y, b, h, 12, 12, saat + 3) * 0.08f;
                    } else if (kette) {
                        // Kleine Ringe, reihenweise versetzt
                        float rx = (x + (y / 4 % 2) * 2) % 4 - 1.5f;
                        float ry = y % 4 - 1.5f;
                        licht += Math.abs(rx * rx + ry * ry - 1.6f) < 1.3f ? 0.16f : -0.3f;
                    } else {
                        // Gehaemmertes, poliertes Metall mit schraegem Lichtstreifen
                        float band = (float) Math.sin((x + y * 0.6f) * 0.17f + rauschen(x, y, b, h, 16, 16, saat) * 0.8f);
                        licht += rauschen(x, y, b, h, 5, 5, saat + 4) * 0.07f + rauschen(x, y, b, h, 12, 1, saat + 5) * 0.035f + band * 0.07f;
                        glanz = Math.max(0, band - 0.72f) * 150 * hoehe[p];
                    }
                    m = 0;
                }
                licht += m * korn;
                z[p] = a << 24 | farbe(f[0][p] * licht + glanz) << 16 | farbe(f[1][p] * licht + glanz) << 8
                        | farbe(f[2][p] * licht + glanz);
            }
        }
        return z;
    }

    private static int farbe(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }

    /** Weiches Rauschen von -1 bis 1 mit Zellen von sx mal sy Pixeln, kachelt am Rand. */
    private static float rauschen(int x, int y, int b, int h, int sx, int sy, int saat) {
        int nx = Math.max(1, b / sx);
        int ny = Math.max(1, h / sy);
        int cx = x / sx;
        int cy = y / sy;
        float u = (x % sx) / (float) sx;
        float v = (y % sy) / (float) sy;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        float o = zufall(cx % nx, cy % ny, saat) * (1 - u) + zufall((cx + 1) % nx, cy % ny, saat) * u;
        float w = zufall(cx % nx, (cy + 1) % ny, saat) * (1 - u) + zufall((cx + 1) % nx, (cy + 1) % ny, saat) * u;
        return o * (1 - v) + w * v;
    }

    private static float zufall(int x, int y, int saat) {
        int n = x * 374761393 + y * 668265263 + saat * 1274126177;
        n = (n ^ n >>> 13) * 1274126177;
        n ^= n >>> 16;
        return (n & 0xFFFF) / 32767.5f - 1;
    }
}
