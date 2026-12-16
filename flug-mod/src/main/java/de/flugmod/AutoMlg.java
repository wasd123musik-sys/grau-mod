package de.flugmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Auto-MLG: Faellt man tief, nimmt die Mod kurz vorm Boden den Wassereimer (Hotbar),
 * schaut nach unten, setzt Wasser und sammelt es nach der Landung wieder ein.
 */
public final class AutoMlg {
    private static final double MIN_FALLHOEHE = 3.5;

    private static boolean wartetAufEinsammeln = false;
    private static int wartezeit = 0;
    private static int alterSlot = -1;
    private static float alterBlick = 0f;
    private static int eimerSlot = -1;

    private AutoMlg() {
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        if (p == null || level == null || mc.gameMode == null) {
            wartetAufEinsammeln = false;
            return;
        }

        if (wartetAufEinsammeln) {
            einsammeln(mc, p);
            return;
        }

        if (!Einstellungen.autoMlg || !Erlaubnis.darf(mc) || mc.gui.screen() != null) {
            return;
        }
        if (p.isCreative() || p.isSpectator() || p.getAbilities().flying || p.isFallFlying()
                || p.isPassenger() || p.isInWater() || p.onClimbable() || p.onGround()) {
            return;
        }
        Vec3 v = p.getDeltaMovement();
        if (v.y > -0.4 || p.fallDistance < MIN_FALLHOEHE) {
            return;
        }
        // Im Nether verdampft Wasser
        if (Boolean.TRUE.equals(level.environmentAttributes().getValue(
                EnvironmentAttributes.WATER_EVAPORATES, p.blockPosition()))) {
            return;
        }

        // Boden unter dem Spieler suchen
        BlockPos start = BlockPos.containing(p.getX(), p.getY(), p.getZ());
        double reichweite = p.blockInteractionRange();
        int suchtiefe = (int) Math.ceil(reichweite) + 2;
        BlockPos boden = null;
        double oberkante = 0;
        for (int dy = 0; dy <= suchtiefe; dy++) {
            BlockPos pos = start.below(dy);
            BlockState st = level.getBlockState(pos);
            if (st.getFluidState().is(Fluids.WATER) || st.getFluidState().is(Fluids.FLOWING_WATER)) {
                return; // landet sowieso im Wasser
            }
            VoxelShape form = st.getCollisionShape(level, pos);
            if (!form.isEmpty()) {
                boden = pos;
                oberkante = pos.getY() + form.max(Direction.Axis.Y);
                break;
            }
        }
        if (boden == null) {
            return;
        }

        double abstandAugen = p.getY() + p.getEyeHeight() - oberkante;
        if (abstandAugen > reichweite - 0.3) {
            return; // noch zu weit weg, naechsten Tick nochmal
        }

        Inventory inv = p.getInventory();
        int slot = -1;
        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).is(Items.WATER_BUCKET)) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            return;
        }

        alterSlot = inv.getSelectedSlot();
        alterBlick = p.getXRot();
        eimerSlot = slot;
        inv.setSelectedSlot(slot);
        p.setXRot(90f);
        mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
        wartetAufEinsammeln = true;
        wartezeit = 0;
    }

    private static void einsammeln(Minecraft mc, LocalPlayer p) {
        wartezeit++;
        boolean gelandet = p.onGround() || p.isInWater();
        if (wartezeit < 3 || (!gelandet && wartezeit < 40)) {
            return;
        }
        Inventory inv = p.getInventory();
        if (gelandet && inv.getSelectedSlot() == eimerSlot && inv.getItem(eimerSlot).is(Items.BUCKET)) {
            p.setXRot(90f);
            mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
        }
        if (alterSlot >= 0 && alterSlot < 9) {
            inv.setSelectedSlot(alterSlot);
        }
        p.setXRot(alterBlick);
        wartetAufEinsammeln = false;
        alterSlot = -1;
        eimerSlot = -1;
    }
}
