package com.hat.apbasesmod.menu;

import com.hat.apbasesmod.economy.EconomyData;
import com.hat.apbasesmod.events.EventsData;
import com.hat.apbasesmod.events.ServerEvent;
import com.hat.apbasesmod.faction.Faction;
import com.hat.apbasesmod.faction.FactionsData;
import com.hat.apbasesmod.menu.admin.AdminMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Menú principal (/infomenu): banco, eventos, facciones y, para los operadores, administración. */
public final class InfoMenu {
    private InfoMenu() {}

    public static void open(ServerPlayer player) {
        ModMenu.Builder menu = ModMenu.builder(3, "Menú de información", InfoMenu::open);

        long balance = EconomyData.get(player.getServer()).getBalance(player.getUUID());
        menu.link(11, MenuItems.icon(ModItems.GOLD_COIN.get(), "Banco", ChatFormatting.GOLD,
                "Saldo: " + balance,
                "",
                "Clic: depositar, retirar e impuesto"), BankMenu::open);

        long active = EventsData.get(player.getServer()).all().stream().filter(ServerEvent::isActive).count();
        menu.link(13, MenuItems.icon(Items.CLOCK, "Eventos", ChatFormatting.AQUA,
                "Eventos activos: " + active,
                "",
                "Clic: ver el calendario de eventos"), EventMenu::open);

        Faction faction = FactionsData.get(player.getServer()).getFactionOf(player.getUUID());
        ItemStack factionIcon = faction != null ? faction.getBanner() : new ItemStack(Items.WHITE_BANNER);
        menu.link(15, MenuItems.icon(factionIcon, "Facciones", ChatFormatting.GREEN,
                faction != null ? "Tu facción: " + faction.getName() : "No pertenecés a ninguna facción.",
                "",
                "Clic: ver las facciones del servidor"), FactionMenu::open);

        if (player.hasPermissions(2)) {
            menu.link(26, MenuItems.icon(Items.COMMAND_BLOCK, "Administración", ChatFormatting.RED,
                    "Solo operadores.",
                    "Impuesto, eventos y facciones."), AdminMenu::open);
        }
        menu.open(player);
    }
}
