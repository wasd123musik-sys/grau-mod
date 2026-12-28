package de.lademod.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import de.lademod.Verwaltung;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gibt Tastendruecke an die Module weiter (nur im Spiel, nicht in Menues oder im Chat). */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void lademod$taste(long fenster, int aktion, KeyEvent e, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (aktion == InputConstants.PRESS && mc.player != null && mc.gui.screen() == null && mc.gui.overlay() == null) {
            Verwaltung.tasteGedrueckt(InputConstants.getKey(e).getValue());
        }
    }
}
