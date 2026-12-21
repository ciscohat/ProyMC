package com.hat.apbasesmod.economy;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Depositar y retirar, con sus mensajes al jugador.
 * Lo usan tanto los comandos (/bank) como el menú del banco, así la lógica está en un solo lugar.
 */
public final class Bank {
    private Bank() {}

    /** Mete al banco todas las monedas del inventario. Devuelve lo depositado (0 si no tenía). */
    public static long depositAll(ServerPlayer player) {
        EconomyData data = EconomyData.get(player.getServer());
        long total = Coins.takeAllCoins(player);
        if (total == 0) {
            error(player, "No tienes monedas en el inventario.");
            return 0;
        }
        data.add(player.getUUID(), total);
        player.sendSystemMessage(Component.literal(
                "Depositaste " + total + ". Saldo: " + data.getBalance(player.getUUID())));
        return total;
    }

    /** Mete al banco exactamente ese monto (con vuelto si hace falta). Devuelve lo depositado, 0 si no se pudo. */
    public static long deposit(ServerPlayer player, long amount) {
        if (Coins.inventoryValue(player) < amount) {
            error(player, "No tienes suficientes monedas en el inventario.");
            return 0;
        }
        if (!Coins.takeExact(player, amount)) {
            error(player, "No tienes espacio en el inventario para el vuelto.");
            return 0;
        }
        EconomyData data = EconomyData.get(player.getServer());
        data.add(player.getUUID(), amount);
        player.sendSystemMessage(Component.literal(
                "Depositaste " + amount + ". Saldo: " + data.getBalance(player.getUUID())));
        return amount;
    }

    /**
     * Saca monedas del banco. Solo entrega lo que entra en el inventario (nada cae al suelo)
     * y descuenta exactamente eso. Devuelve lo retirado.
     */
    public static long withdraw(ServerPlayer player, long amount) {
        EconomyData data = EconomyData.get(player.getServer());
        if (amount <= 0) {
            return 0;
        }
        if (data.getBalance(player.getUUID()) < amount) {
            error(player, "Saldo insuficiente.");
            return 0;
        }
        long given = Coins.giveCoinsThatFit(player, amount);
        if (given == 0) {
            error(player, "No tienes espacio en el inventario para recibir monedas.");
            return 0;
        }
        data.remove(player.getUUID(), given);
        String note = given < amount ? " (no te entraba más en el inventario; el resto sigue en el banco)" : "";
        player.sendSystemMessage(Component.literal(
                "Retiraste " + given + note + ". Saldo: " + data.getBalance(player.getUUID())));
        return given;
    }

    /** Retira todo el saldo (con el tope MAX_WITHDRAW y lo que entre en el inventario). */
    public static long withdrawAll(ServerPlayer player) {
        long balance = EconomyData.get(player.getServer()).getBalance(player.getUUID());
        if (balance == 0) {
            error(player, "No tienes saldo en el banco.");
            return 0;
        }
        return withdraw(player, Math.min(balance, Coins.MAX_WITHDRAW));
    }

    private static void error(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.RED));
    }
}
