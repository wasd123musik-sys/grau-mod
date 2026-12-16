package de.flugmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.permissions.Permissions;

/** OP-Sperre fuer alle Funktionen: Einzelspieler immer, auf Servern nur mit OP (Stufe 2+). */
public final class Erlaubnis {
    private Erlaubnis() {
    }

    public static boolean darf(Minecraft mc) {
        if (mc.getSingleplayerServer() != null) {
            return true;
        }
        LocalPlayer spieler = mc.player;
        return spieler != null && spieler.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }
}
