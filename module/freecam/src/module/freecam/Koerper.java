package module.freecam;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.UUID;

/** Zeigt die eigene Figur, waehrend die Kamera unterwegs ist (Minecraft blendet sie sonst aus). Nur auf diesem Bildschirm. */
final class Koerper extends RemotePlayer {
    private final PlayerSkin skin;

    Koerper(ClientLevel welt, LocalPlayer p) {
        super(welt, p.getGameProfile());
        this.skin = p.getSkin();
        setId(-73_120_001);
        setUUID(UUID.randomUUID());
        getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, p.getEntityData().get(DATA_PLAYER_MODE_CUSTOMISATION));
        setMainArm(p.getMainArm());
        angleichen(p);
        setOldPosAndRot();
        yBodyRotO = yBodyRot;
        yHeadRotO = yHeadRot;
    }

    void angleichen(LocalPlayer p) {
        setPos(p.position());
        setYRot(p.getYRot());
        setXRot(p.getXRot());
        yHeadRot = p.yHeadRot;
        yBodyRot = p.yBodyRot;
        setPose(p.getPose());
        for (EquipmentSlot s : EquipmentSlot.values()) {
            setItemSlot(s, p.getItemBySlot(s));
        }
    }

    @Override
    public PlayerSkin getSkin() {
        return skin;
    }

    @Override
    public boolean shouldShowName() {
        return false;
    }

    // Darf die echte Figur nicht wegschieben und nicht angeklickt werden
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(Entity e) {
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
