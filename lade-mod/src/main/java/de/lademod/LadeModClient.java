package de.lademod;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/** Lade-Mod: holt neue Module aus GitHub, waehrend das Spiel laeuft, und fragt vorher. */
public final class LadeModClient implements ClientModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("Lade-Mod");

    static KeyMapping menue;
    static KeyMapping ja;
    static KeyMapping nein;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category kategorie =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("lademod", "lademod"));
        menue = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.lademod.menue", InputConstants.KEY_K, kategorie));
        ja = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.lademod.ja", InputConstants.KEY_J, kategorie));
        nein = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.lademod.nein", InputConstants.KEY_N, kategorie));

        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> Verwaltung.spielGestartet());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Verwaltung.spielEndet());
        ClientTickEvents.START_CLIENT_TICK.register(mc -> Verwaltung.tick(mc, true));
        ClientTickEvents.END_CLIENT_TICK.register(LadeModClient::tick);
        ClientSendMessageEvents.ALLOW_COMMAND.register(zeile -> !Verwaltung.befehl(zeile));

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("lademod", "anzeige"), (g, zeit) -> {
            Minecraft mc = Minecraft.getInstance();
            Verwaltung.zeichnen(g, mc);
            Karte.zeichnen(g, mc);
        });

        ScreenEvents.AFTER_INIT.register((mc, screen, breite, hoehe) -> {
            if (screen instanceof TitleScreen || screen instanceof PauseScreen) {
                Screens.getWidgets(screen).add(Button.builder(knopfText(), b -> mc.gui.setScreen(new LadeMenue(screen)))
                        .bounds(6, 6, 110, 20).build());
            }
        });
    }

    private static Component knopfText() {
        int n = Verwaltung.anzahlFragen();
        return Component.literal(n > 0 ? "Lade-Mod §a(" + n + " neu)" : "Lade-Mod");
    }

    private static void tick(Minecraft mc) {
        Verwaltung.tick(mc, false);
        Karte.tick(mc);
        while (menue.consumeClick()) {
            if (mc.gui.screen() == null) {
                mc.gui.setScreen(new LadeMenue(null));
            }
        }
        while (ja.consumeClick()) {
            Eintrag x = Verwaltung.naechsteFrage();
            if (x != null) {
                Verwaltung.installieren(x);
            }
        }
        while (nein.consumeClick()) {
            Eintrag x = Verwaltung.naechsteFrage();
            if (x != null) {
                Verwaltung.ablehnen(x);
                Verwaltung.hinweis("§7Okay. Mit " + name(menue) + " kannst du es später laden");
            }
        }
    }

    static String name(KeyMapping k) {
        return k.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
    }
}
