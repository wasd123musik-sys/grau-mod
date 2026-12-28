package module.licht;

import com.mojang.blaze3d.platform.InputConstants;
import de.lademod.api.Kontext;
import de.lademod.api.Modul;
import de.lademod.api.Schalter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Alles hell: Nachtsicht nur auf dem eigenen Bildschirm, ohne Symbol und ohne Blasen. */
public final class Licht implements Modul {
    private Schalter an;
    /** Der von uns gesetzte Effekt, damit ein echter Nachtsicht-Trank nie geloescht wird. */
    private MobEffectInstance unserer;

    @Override
    public void start(Kontext k) {
        an = k.schalter("an", "Licht", true);
        k.taste("umschalten", "Licht an/aus", InputConstants.KEY_G, () ->
                k.meldung(an.umschalten() ? "§aLicht: AN" : "§cLicht: AUS"));
        k.jedenTick(this::tick);
    }

    private void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) {
            unserer = null;
            return;
        }
        if (!an.an()) {
            weg(p);
            return;
        }
        if (!p.hasEffect(MobEffects.NIGHT_VISION)) {
            unserer = new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION,
                    0, false, false, false);
            p.forceAddEffect(unserer, null);
        }
    }

    private void weg(LocalPlayer p) {
        if (unserer != null && p.getEffect(MobEffects.NIGHT_VISION) == unserer) {
            p.removeEffectNoUpdate(MobEffects.NIGHT_VISION);
        }
        unserer = null;
    }

    @Override
    public void stopp(Kontext k) {
        if (k.mc().player != null) {
            weg(k.mc().player);
        }
    }
}
