package de.flugmod;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;

import java.util.UUID;

/**
 * Flug-Mod: Ue schaltet das Fliegen an/aus (nur mit OP-Rechten oder im Einzelspieler).
 * Wenn an: zweimal Springen = fliegen (wie im Kreativ-Modus).
 * V oeffnet die Leiste fuer die Geschwindigkeit.
 */
public class FlugModClient implements ClientModInitializer {
    public static final float NORMAL_TEMPO = 0.05f;

    public static boolean an = false;

    /** Taste rechts neben P - auf deutscher Tastatur das Ue. */
    private static final int TASTE_UE = 47;

    private static KeyMapping umschaltTaste;
    private static KeyMapping tempoTaste;

    @Override
    public void onInitializeClient() {
        Einstellungen.laden();

        KeyMapping.Category kategorie =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("flugmod", "flug"));

        umschaltTaste = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.flugmod.umschalten", TASTE_UE, kategorie));
        tempoTaste = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.flugmod.tempo", InputConstants.KEY_V, kategorie));

        ClientTickEvents.END_CLIENT_TICK.register(FlugModClient::tick);
    }

    private static void tick(Minecraft mc) {
        while (umschaltTaste.consumeClick()) {
            if (!an && !darfFliegen(mc)) {
                mc.gui.hud.setOverlayMessage(Component.literal(
                        "\u00a7cFliegen geht nur mit OP-Rechten auf diesem Server"), false);
                continue;
            }
            an = !an;
            mc.gui.hud.setOverlayMessage(Component.literal(an
                    ? "§aFliegen: AN §7(2x Springen zum Fliegen, V = Tempo)"
                    : "§cFliegen: AUS"), false);
            if (!an) {
                ausschalten(mc);
            }
        }
        while (tempoTaste.consumeClick()) {
            if (mc.gui.screen() == null) {
                mc.gui.setScreen(new TempoScreen());
            }
        }

        LocalPlayer spieler = mc.player;
        if (spieler == null || !an) {
            return;
        }
        if (!darfFliegen(mc)) {
            // OP weg (oder anderer Server) -> Fliegen automatisch aus
            an = false;
            ausschalten(mc);
            mc.gui.hud.setOverlayMessage(Component.literal(
                    "\u00a7cKeine OP-Rechte - Fliegen ist jetzt aus"), false);
            return;
        }

        Abilities f = spieler.getAbilities();
        if (istKreativ(spieler.isCreative(), spieler.isSpectator())) {
            // Im Kreativ-Modus darf man schon fliegen - hier nur das Tempo erhoehen
            f.setFlyingSpeed(NORMAL_TEMPO * Einstellungen.tempo);
            return;
        }
        f.mayfly = true;
        f.setFlyingSpeed(NORMAL_TEMPO * Einstellungen.tempo);
        aufServerSetzen(mc, spieler.getUUID(), true);
    }

    private static void ausschalten(Minecraft mc) {
        LocalPlayer spieler = mc.player;
        if (spieler == null) {
            return;
        }
        Abilities f = spieler.getAbilities();
        if (istKreativ(spieler.isCreative(), spieler.isSpectator())) {
            f.setFlyingSpeed(NORMAL_TEMPO);
            return;
        }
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

    /** Einzelspieler: immer erlaubt. Server: nur mit OP-Rechten (Stufe 2 oder hoeher). */
    private static boolean darfFliegen(Minecraft mc) {
        if (mc.getSingleplayerServer() != null) {
            return true;
        }
        LocalPlayer spieler = mc.player;
        return spieler != null && spieler.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    private static boolean istKreativ(boolean kreativ, boolean zuschauer) {
        return kreativ || zuschauer;
    }
}
