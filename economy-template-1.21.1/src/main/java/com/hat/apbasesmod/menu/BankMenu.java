package com.hat.apbasesmod.menu;

import com.hat.apbasesmod.economy.Bank;
import com.hat.apbasesmod.economy.Coins;
import com.hat.apbasesmod.economy.EconomyData;
import com.hat.apbasesmod.economy.TaxData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Menú del banco: depositar y retirar (con montos fijos o todo) e información del impuesto. */
public final class BankMenu {
    private BankMenu() {}

    // Montos de los botones de depósito y de retiro, de izquierda a derecha.
    private static final long[] AMOUNTS = {1, 5, 10, 20, 50, 100, 500};

    public static void open(ServerPlayer player) {
        long balance = EconomyData.get(player.getServer()).getBalance(player.getUUID());
        long inInventory = Coins.inventoryValue(player);

        ModMenu.Builder menu = ModMenu.builder(3, "Banco", BankMenu::open);
        menu.item(8, Manual.BANK.item(player));
        menu.button(4, MenuItems.icon(ModItems.GOLD_COIN.get(), "Tu saldo: " + balance, ChatFormatting.GOLD,
                "Valor de las monedas en tu inventario: " + inInventory,
                "",
                "Cobre = " + Coins.COPPER_VALUE + ", Plata = " + Coins.SILVER_VALUE + ", Oro = " + Coins.GOLD_VALUE,
                "",
                "Clic: ver tu saldo en monedas"), (p, click) -> {
            // Se vuelve a leer el saldo: pudo cambiar con el menú abierto (un /pay, el impuesto...).
            long current = EconomyData.get(p.getServer()).getBalance(p.getUUID());
            p.sendSystemMessage(Component.literal("Tu saldo: " + current + " = " + Coins.breakdown(current) + ".")
                    .withStyle(ChatFormatting.GOLD));
        });

        menu.link(11, MenuItems.icon(Items.HOPPER, "Depositar", ChatFormatting.GREEN,
                "Guarda en el banco monedas de tu inventario.",
                "",
                "Clic: elegir cuánto depositar"), BankMenu::openDeposit);

        menu.link(13, MenuItems.icon(Items.DISPENSER, "Retirar", ChatFormatting.YELLOW,
                "Saca monedas del banco a tu inventario.",
                "",
                "Clic: elegir cuánto retirar"), BankMenu::openWithdraw);

        TaxData tax = TaxData.get(player.getServer());
        menu.item(15, MenuItems.icon(Items.PAPER, "Impuesto", ChatFormatting.RED, tax.infoFor(balance)));

        menu.back(18, InfoMenu::open);
        menu.open(player);
    }

    public static void openDeposit(ServerPlayer player) {
        long balance = EconomyData.get(player.getServer()).getBalance(player.getUUID());
        long inInventory = Coins.inventoryValue(player);

        ModMenu.Builder menu = ModMenu.builder(3, "Depositar en el banco", BankMenu::openDeposit);
        menu.item(8, Manual.DEPOSIT.item(player));
        menu.item(4, MenuItems.icon(ModItems.GOLD_COIN.get(), "En tu inventario: " + inInventory, ChatFormatting.GOLD,
                "Saldo en el banco: " + balance,
                "",
                "Si no tienes el monto justo,",
                "se te devuelve el vuelto."));

        int slot = 10;
        for (long amount : AMOUNTS) {
            boolean canAfford = inInventory >= amount;
            ItemStack icon = new ItemStack(coinFor(amount), (int) Math.min(amount, 64));
            menu.button(slot++, MenuItems.icon(icon, "Depositar " + amount,
                    canAfford ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY,
                    canAfford ? "Clic: depositar " + amount : "No tienes suficientes monedas"), (p, click) -> {
                Bank.deposit(p, amount);
                openDeposit(p);
            });
        }

        menu.button(22, MenuItems.icon(Items.CHEST, "Depositar todo", ChatFormatting.GREEN,
                "Deposita todas las monedas",
                "de tu inventario (" + inInventory + ")."), (p, click) -> {
            Bank.depositAll(p);
            openDeposit(p);
        });

        menu.back(18, BankMenu::open);
        menu.open(player);
    }

    public static void openWithdraw(ServerPlayer player) {
        long balance = EconomyData.get(player.getServer()).getBalance(player.getUUID());

        ModMenu.Builder menu = ModMenu.builder(3, "Retirar del banco", BankMenu::openWithdraw);
        menu.item(8, Manual.WITHDRAW.item(player));
        menu.item(4, MenuItems.icon(ModItems.GOLD_COIN.get(), "Tu saldo: " + balance, ChatFormatting.GOLD,
                "Solo se entrega lo que entra en tu inventario;",
                "el resto queda en el banco."));

        int slot = 10;
        for (long amount : AMOUNTS) {
            boolean canAfford = balance >= amount;
            ItemStack icon = new ItemStack(coinFor(amount), (int) Math.min(amount, 64));
            menu.button(slot++, MenuItems.icon(icon, "Retirar " + amount,
                    canAfford ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY,
                    canAfford ? "Clic: retirar " + amount : "Saldo insuficiente"), (p, click) -> {
                Bank.withdraw(p, amount);
                openWithdraw(p);
            });
        }

        menu.button(22, MenuItems.icon(Items.CHEST, "Retirar todo", ChatFormatting.GREEN,
                "Retira todo tu saldo (" + balance + "),",
                "o lo que entre en tu inventario."), (p, click) -> {
            Bank.withdrawAll(p);
            openWithdraw(p);
        });

        menu.back(18, BankMenu::open);
        menu.open(player);
    }

    private static Item coinFor(long amount) {
        if (amount >= Coins.GOLD_VALUE) return ModItems.GOLD_COIN.get();
        if (amount >= Coins.SILVER_VALUE) return ModItems.SILVER_COIN.get();
        return ModItems.COPPER_COIN.get();
    }
}
