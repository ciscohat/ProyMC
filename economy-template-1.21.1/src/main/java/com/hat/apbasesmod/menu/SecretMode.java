package com.hat.apbasesmod.menu;

import com.hat.apbasesmod.APBasesMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Easter egg: en el menú principal, 6 clics en la esquina superior izquierda y después 7 en la superior derecha
 * cambian los manuales de todos los menús (ver Manual) a chileno flaite. Es por jugador y repetir la secuencia lo desactiva.
 */
final class SecretMode {
    private static final int LEFT_CLICKS = 6;
    private static final int RIGHT_CLICKS = 7;
    private static final String KEY = APBasesMod.MODID + "_secret";

    // Hay una instancia por menú abierto: al cerrar el menú, la cuenta empieza de cero.
    private int left = 0;
    private int right = 0;

    void clickLeft() {
        if (right > 0) { // volvió a la izquierda a mitad de camino: empieza de nuevo
            left = 0;
            right = 0;
        }
        left++;
    }

    /** Devuelve true si con este clic se completó la secuencia. */
    boolean clickRight(ServerPlayer player) {
        // Se aceptan clics de más a la izquierda: al hacer clic muy rápido es fácil pasarse.
        if (left < LEFT_CLICKS) {
            left = 0;
            return false;
        }
        if (++right == RIGHT_CLICKS) {
            left = 0;
            right = 0;
            toggle(player);
            return true;
        }
        return false;
    }

    static boolean isActive(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(KEY);
    }

    private static void toggle(ServerPlayer player) {
        boolean active = !isActive(player);
        // Lo que está dentro de PERSISTED_NBT_TAG se conserva al morir y al reconectarse.
        CompoundTag data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        data.putBoolean(KEY, active);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
        player.sendSystemMessage(Component.literal(active ? "Secreto Activado" : "Secreto Desactivado"));
    }
}
