package module.fliegen;

import com.mojang.blaze3d.platform.InputConstants;
import de.lademod.api.Kontext;
import de.lademod.api.Modul;
import de.lademod.api.Regler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;

import java.util.UUID;

/** Fliegen wie im Kreativ-Modus, mit einstellbarem Tempo. */
public final class Fliegen implements Modul {
    private static final float NORMAL = 0.05f;

    private Kontext k;
    private Regler tempo;
    private boolean an = false;

    @Override
    public void start(Kontext k) {
        this.k = k;
        tempo = k.regler("tempo", "Flug-Tempo", 0.5, 10, 0.5, 1);
        k.taste("umschalten", "Fliegen an/aus", InputConstants.KEY_H, this::umschalten);
        k.jedenTick(this::tick);
    }

    private void umschalten() {
        if (!an && !k.hatRechte()) {
            k.meldung("§cFliegen geht hier nur mit OP-Rechten");
            return;
        }
        an = !an;
        if (an) {
            k.meldung("§aFliegen: AN §7(zweimal Springen)");
        } else {
            aus(k.mc());
            k.meldung("§cFliegen: AUS");
        }
    }

    private void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) {
            an = false;
            return;
        }
        if (!an) {
            return;
        }
        if (!k.hatRechte()) {
            an = false;
            aus(mc);
            k.meldung("§cKeine OP-Rechte mehr, Fliegen ist aus");
            return;
        }
        Abilities a = p.getAbilities();
        a.setFlyingSpeed(NORMAL * (float) tempo.wert());
        if (!p.isCreative() && !p.isSpectator()) {
            a.mayfly = true;
            server(mc, p.getUUID(), true);
        }
    }

    private void aus(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) {
            return;
        }
        Abilities a = p.getAbilities();
        a.setFlyingSpeed(NORMAL);
        if (!p.isCreative() && !p.isSpectator()) {
            a.mayfly = false;
            a.flying = false;
            server(mc, p.getUUID(), false);
        }
    }

    /** Im Einzelspieler auch dem eingebauten Server Bescheid sagen, sonst gibt es Fallschaden. */
    private static void server(Minecraft mc, UUID id, boolean erlaubt) {
        IntegratedServer s = mc.getSingleplayerServer();
        if (s == null) {
            return;
        }
        s.execute(() -> {
            ServerPlayer sp = s.getPlayerList().getPlayer(id);
            if (sp == null || sp.isCreative() || sp.isSpectator()) {
                return;
            }
            Abilities a = sp.getAbilities();
            a.mayfly = erlaubt;
            if (!erlaubt) {
                a.flying = false;
            }
        });
    }

    @Override
    public void stopp(Kontext k) {
        if (an) {
            an = false;
            aus(k.mc());
        }
    }
}
