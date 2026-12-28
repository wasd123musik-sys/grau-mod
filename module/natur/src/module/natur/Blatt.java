package module.natur;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ein loses Blatt. Gibt es nur auf diesem Bildschirm, der Server weiss nichts davon. */
final class Blatt extends Display.ItemDisplay {
    private final float hoehe;
    private final boolean kirsche;
    private boolean wirbel;
    private int restzeit;
    private double vx;
    private double vy;
    private double vz;
    private float dreh;
    private boolean liegt;
    private int alter;

    Blatt(ClientLevel welt, int id, int sorte, double x, double y, double z) {
        super(EntityTypes.ITEM_DISPLAY, welt);
        setId(id);
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace("natur_blatt" + sorte));
        getSlot(0).set(s);
        hoehe = 0.02f + random.nextFloat() * 0.03f; // sonst flimmern uebereinander liegende Blaetter
        alter = random.nextInt(20);
        kirsche = sorte == 5;
        restzeit = 700 + random.nextInt(1100);
        setPos(x, y + hoehe, z);
        setYRot(random.nextFloat() * 360f);
        setXRot(random.nextFloat() * 16f - 8f);
        setOldPosAndRot();
    }

    /** Kirschblueten verschwinden nach einer Weile am Boden, damit immer neue herunterrieseln koennen. */
    boolean vergangen() {
        return (kirsche || wirbel) && restzeit <= 0;
    }

    /** Aus dem Laub am Boden aufgewirbelt: bleibt nur eine Weile. */
    Blatt alsWirbel() {
        wirbel = true;
        restzeit = 300 + random.nextInt(300);
        return this;
    }

    void schubsen(double x, double y, double z) {
        vx += x;
        vy = Math.min(0.32, vy + y);
        vz += z;
        dreh += (random.nextFloat() - 0.5f) * 50f;
        liegt = false;
    }

    @Override
    public void tick() {
        super.tick();
        alter++;
        if (liegt) {
            restzeit--;
        }
        if (liegt && alter % 10 != 0) {
            return; // liegt still, nur ab und zu nachsehen, ob der Boden noch da ist
        }
        double boden = boden();
        double y = getY();
        if (liegt) {
            if (y - boden < 0.06) {
                return;
            }
            liegt = false;
        }
        boolean unten = y + vy <= boden + hoehe;
        if (unten) {
            vx *= 0.62;
            vz *= 0.62;
            dreh *= 0.6f;
            vy = 0;
            y = boden + hoehe;
            setXRot(getXRot() * 0.6f);
            if (vx * vx + vz * vz < 0.00002) {
                vx = 0;
                vz = 0;
                dreh = 0;
                liegt = true;
            }
        } else {
            // Schaukelt beim Fallen hin und her
            double w = (alter + getId() % 40) * 0.22;
            vx = vx * 0.93 + Math.cos(w) * 0.004;
            vz = vz * 0.93 + Math.sin(w * 0.8) * 0.004;
            vy = Math.max(kirsche ? -0.042 : -0.075, vy * 0.94 - 0.012);
            dreh = dreh * 0.95f + (float) Math.sin(w) * 0.5f;
            setXRot((float) Math.sin(w) * 28f);
            y += vy;
        }
        double nx = getX() + vx;
        double nz = getZ() + vz;
        BlockPos vorne = BlockPos.containing(nx, y + 0.08, nz);
        VoxelShape s = level().getBlockState(vorne).getCollisionShape(level(), vorne);
        if (!s.isEmpty() && vorne.getY() + s.max(Direction.Axis.Y) > y + 0.1) {
            vx *= -0.3; // Wand
            vz *= -0.3;
            nx = getX();
            nz = getZ();
        }
        setYRot(getYRot() + dreh);
        setPos(nx, y, nz);
    }

    // Hinter einem und weit weg gar nicht erst zeichnen
    @Override
    public boolean affectedByCulling() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 26 * 26;
    }

    private double boden() {
        BlockPos p = BlockPos.containing(getX(), getY() + 0.02, getZ());
        for (int i = 0; i < 3; i++) {
            BlockState b = level().getBlockState(p);
            if (!b.getFluidState().isEmpty()) {
                return p.getY() + 0.89; // schwimmt oben
            }
            VoxelShape s = b.getCollisionShape(level(), p);
            if (!s.isEmpty()) {
                double oben = p.getY() + s.max(Direction.Axis.Y);
                if (oben <= getY() + 0.3) {
                    return oben;
                }
            }
            p = p.below();
        }
        return p.getY() - 5;
    }
}
