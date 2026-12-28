package module.freecam;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;

/**
 * Unsichtbarer Punkt, durch den man schaut. Ist nicht in der Welt angemeldet.
 * Minecraft dreht mit der Maus immer die Figur; diese Drehung wird hier abgezogen und der Kamera gegeben.
 */
final class Kamera extends Marker {
    private final LocalPlayer figur;
    private final float festY;
    private final float festX;

    Kamera(ClientLevel welt, LocalPlayer figur) {
        super(EntityTypes.MARKER, welt);
        this.figur = figur;
        this.festY = figur.getYRot();
        this.festX = figur.getXRot();
        setYRot(festY);
        setXRot(festX);
        setPos(figur.getEyePosition());
        setOldPosAndRot();
    }

    void weiter(Vec3 schritt) {
        drehungHolen();
        setOldPosAndRot();
        setPos(position().add(schritt));
    }

    private void drehungHolen() {
        float dy = figur.getYRot() - festY;
        float dx = figur.getXRot() - festX;
        if (dy == 0 && dx == 0) {
            return;
        }
        setYRot(getYRot() + dy);
        setXRot(Math.max(-90f, Math.min(90f, getXRot() + dx)));
        figur.setYRot(festY);
        figur.setXRot(festX);
        figur.yRotO = festY;
        figur.xRotO = festX;
    }

    // Wird jedes Bild nach der Mausbewegung abgefragt, darum dreht sich die Kamera ohne Ruckeln
    @Override
    public float getViewYRot(float teil) {
        drehungHolen();
        return getYRot();
    }

    @Override
    public float getViewXRot(float teil) {
        drehungHolen();
        return getXRot();
    }
}
