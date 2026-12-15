package de.flugmod;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

/**
 * Flug-Mod: F11 schaltet das Fliegen an/aus.
 * Wenn an: zweimal Springen = fliegen (wie im Kreativ-Modus).
 * V oeffnet die Leiste fuer die Geschwindigkeit.
 */
public class FlugModClient implements ClientModInitializer {
    public static final float NORMAL_TEMPO = 0.05f;

    public static boolean an = false;

    private static KeyMapping umschaltTaste;
    private static KeyMapping tempoTaste;

    @Override
    public void onInitializeClient() {
        Einstellungen.laden();

        KeyMapping.Category kategorie =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("flugmod", "flug"));

        umschaltTaste = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.flugmod.umschalten", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F11, kategorie));
        tempoTaste = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.flugmod.tempo", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, kategorie));

        ClientTickEvents.END_CLIENT_TICK.register(FlugModClient::tick);
    }

    private static void tick(Minecraft mc) {
        while (umschaltTaste.consumeClick()) {
            an = !an;
            mc.gui.setOverlayMessage(Component.literal(an
                    ? "§aFliegen: AN §7(2x Springen zum Fliegen, V = Tempo)"
                    : "§cFliegen: AUS"), false);
            if (!an) {
                ausschalten(mc);
            }
        }
        while (tempoTaste.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new TempoScreen());
            }
        }

        LocalPlayer spieler = mc.player;
        if (spieler == null || !an || istKreativ(spieler.isCreative(), spieler.isSpectator())) {
            return;
        }

        Abilities f = spieler.getAbilities();
        f.mayfly = true;
        f.setFlyingSpeed(NORMAL_TEMPO * Einstellungen.tempo);
        aufServerSetzen(mc, spieler.getUUID(), true);
    }

    private static void ausschalten(Minecraft mc) {
        LocalPlayer spieler = mc.player;
        if (spieler == null || istKreativ(spieler.isCreative(), spieler.isSpectator())) {
            return;
        }
        Abilities f = spieler.getAbilities();
        f.mayfly = false;
        f.flying = false;
        f.setFlyingSpeed(NORMAL_TEMPO);
        aufServerSetzen(mc, spieler.getUUID(), false);
    }

    /** Im Einzelspieler auch dem eingebauten Server Bescheid sagen, damit man nicht zurueckfaellt. */
    private static void aufServerSetzen(Minecraft mc, UUID id, boolean fliegenErlaubt) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        float tempo = fliegenErlaubt ? NORMAL_TEMPO * Einstellungen.tempo : NORMAL_TEMPO;
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp == null || istKreativ(sp.isCreative(), sp.isSpectator())) {
                return;
            }
            Abilities f = sp.getAbilities();
            boolean geaendert = f.mayfly != fliegenErlaubt || f.getFlyingSpeed() != tempo;
            f.mayfly = fliegenErlaubt;
            if (!fliegenErlaubt) {
                f.flying = false;
            }
            f.setFlyingSpeed(tempo);
            if (geaendert) {
                sp.onUpdateAbilities();
            }
        });
    }

    private static boolean istKreativ(boolean kreativ, boolean zuschauer) {
        return kreativ || zuschauer;
    }
}
