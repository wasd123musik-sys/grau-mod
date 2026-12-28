package de.lademod.api;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

/** Taste eines Moduls. Kann im Einstellungs-Menue des Moduls umgestellt werden. */
public final class Taste {
    public static final int KEINE = -1;

    public final String id;
    public final String name;
    final Runnable beimDruecken;
    private final Kontext k;
    private int code;

    Taste(Kontext k, String id, String name, int standard, Runnable beimDruecken) {
        this.k = k;
        this.id = id;
        this.name = name;
        this.beimDruecken = beimDruecken;
        int c = standard;
        String s = k.wert("taste." + id);
        if (s != null) {
            try {
                c = Integer.parseInt(s);
            } catch (NumberFormatException e) {
                c = standard;
            }
        }
        this.code = c;
    }

    public int code() {
        return code;
    }

    public void setzen(int neu) {
        code = neu;
        k.merken("taste." + id, Integer.toString(neu));
    }

    /** true, solange die Taste gehalten wird (nicht in Menues und nicht im Chat). */
    public boolean gehalten() {
        Minecraft mc = Minecraft.getInstance();
        return code != KEINE && mc.gui.screen() == null && InputConstants.isKeyDown(code);
    }

    public String text() {
        return code == KEINE ? "keine"
                : InputConstants.Type.KEYBOARD.getOrCreate(code).getDisplayName().getString().toUpperCase(java.util.Locale.ROOT);
    }
}
