package com.hat.apbasesmod.menu.admin;

import com.hat.apbasesmod.economy.EconomyData;
import com.hat.apbasesmod.economy.TaxData;
import com.hat.apbasesmod.events.EventTimes;
import com.hat.apbasesmod.events.EventsData;
import com.hat.apbasesmod.faction.FactionsData;
import com.hat.apbasesmod.menu.InfoMenu;
import com.hat.apbasesmod.menu.Manual;
import com.hat.apbasesmod.menu.MenuItems;
import com.hat.apbasesmod.menu.ModMenu;
import com.hat.apbasesmod.menu.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;

/**
 * Menú de administración (solo operadores): /adminmenu o el botón del menú principal.
 * Desde aquí se cambia todo lo que ven los jugadores en sus menús: impuesto, eventos y facciones.
 */
public final class AdminMenu {
    private AdminMenu() {}

    private static final long HOUR = 60L * 60 * 1000;

    public static void open(ServerPlayer player) {
        ModMenu.Builder menu = ModMenu.builder(3, "Administración", AdminMenu::open).opOnly();
        menu.item(4, Manual.ADMIN.item(player));

        TaxData tax = TaxData.get(player.getServer());
        menu.link(11, MenuItems.icon(ModItems.GOLD_COIN.get(), "Banco e impuesto", ChatFormatting.GOLD,
                tax.isEnabled() ? "Impuesto: " + tax.getPercent() + "% cada " + tax.getIntervalDays() + " días"
                        : "Impuesto desactivado",
                "",
                "Clic: configurar"), AdminMenu::openTax);

        int events = EventsData.get(player.getServer()).all().size();
        menu.link(13, MenuItems.icon(Items.CLOCK, "Eventos", ChatFormatting.AQUA,
                events + " evento(s)",
                "",
                "Clic: crear y editar eventos"), AdminEventMenu::openList);

        int factions = FactionsData.get(player.getServer()).all().size();
        menu.link(15, MenuItems.icon(Items.WHITE_BANNER, "Facciones", ChatFormatting.GREEN,
                factions + " facción(es)",
                "",
                "Clic: editar facciones"), AdminFactionMenu::openList);

        menu.link(22, MenuItems.icon(Items.PLAYER_HEAD, "Jugadores", ChatFormatting.YELLOW,
                player.getServer().getPlayerCount() + " conectado(s)",
                "",
                "Clic: editar raza y Favores del arquitecto"), AdminPlayerMenu::openList);

        menu.back(18, InfoMenu::open);
        menu.open(player);
    }

    // --- Impuesto ---

    public static void openTax(ServerPlayer player) {
        TaxData tax = TaxData.get(player.getServer());
        EconomyData economy = EconomyData.get(player.getServer());
        long totalBank = economy.balances().values().stream().mapToLong(Long::longValue).sum();
        long estimate = economy.balances().values().stream().mapToLong(tax::taxFor).sum();

        ModMenu.Builder menu = ModMenu.builder(4, "Admin · Impuesto", AdminMenu::openTax).opOnly();
        menu.item(8, Manual.ADMIN_TAX.item(player));

        menu.item(4, MenuItems.icon(Items.PAPER, "Resumen", ChatFormatting.GOLD,
                tax.isEnabled() ? "Activo" : "Desactivado (0%)",
                "Porcentaje: " + tax.getPercent() + "%",
                "Cada: " + tax.getIntervalDays() + " día(s)",
                "Próximo cobro: " + (tax.getNextCollection() > 0
                        ? EventTimes.formatDateTime(tax.getNextCollection()) : "sin programar"),
                "",
                "Total en el banco: " + totalBank,
                "Se recaudaría: " + estimate));

        // Fila 2: porcentaje.
        menu.button(10, minus("-5 %"), (p, c) -> changePercent(p, -5));
        menu.button(11, minus("-1 %"), (p, c) -> changePercent(p, -1));
        menu.item(13, MenuItems.icon(Items.GOLD_NUGGET, "Porcentaje: " + tax.getPercent() + "%", ChatFormatting.GOLD,
                "Parte del saldo del banco que se cobra.",
                "0% = sin impuesto."));
        menu.button(15, plus("+1 %"), (p, c) -> changePercent(p, 1));
        menu.button(16, plus("+5 %"), (p, c) -> changePercent(p, 5));

        // Fila 3: cada cuántos días y fecha del próximo cobro.
        menu.button(18, minus("-1 día de intervalo"), (p, c) -> changeInterval(p, -1));
        menu.item(19, MenuItems.icon(Items.REPEATER, "Cada " + tax.getIntervalDays() + " día(s)",
                ChatFormatting.AQUA, "Frecuencia del cobro."));
        menu.button(20, plus("+1 día de intervalo"), (p, c) -> changeInterval(p, 1));

        menu.button(22, minus("Próximo cobro -1 h"), (p, c) -> shiftNext(p, -HOUR));
        menu.button(23, MenuItems.icon(Items.CLOCK, "Reprogramar", ChatFormatting.AQUA,
                "Próximo cobro: " + (tax.getNextCollection() > 0
                        ? EventTimes.formatDateTime(tax.getNextCollection()) : "sin programar"),
                "",
                "Clic: próximo cobro = ahora + intervalo"), (p, c) -> {
            TaxData.get(p.getServer()).reschedule(System.currentTimeMillis());
            openTax(p);
        });
        menu.button(24, plus("Próximo cobro +1 h"), (p, c) -> shiftNext(p, HOUR));
        menu.button(25, plus("Próximo cobro +1 día"), (p, c) -> shiftNext(p, TaxData.DAY));

        menu.button(31, MenuItems.icon(Items.ANVIL, "Cobrar ahora", ChatFormatting.RED,
                "Cobra el impuesto a todos ahora mismo",
                "y programa el siguiente.",
                "",
                "Shift + clic para confirmar."), (p, click) -> {
            if (click != ClickType.QUICK_MOVE) {
                p.sendSystemMessage(Component.literal("Mantén Shift y haz clic para cobrar."));
                return;
            }
            TaxData data = TaxData.get(p.getServer());
            if (data.getPercent() == 0) {
                p.sendSystemMessage(Component.literal("El impuesto está en 0%.").withStyle(ChatFormatting.RED));
                return;
            }
            long total = data.collect(p.getServer());
            p.sendSystemMessage(Component.literal("Impuesto cobrado: " + total + " monedas en total."));
            openTax(p);
        });

        menu.back(27, AdminMenu::open);
        menu.open(player);
    }

    private static void changePercent(ServerPlayer player, int delta) {
        TaxData tax = TaxData.get(player.getServer());
        tax.setPercent(tax.getPercent() + delta);
        openTax(player);
    }

    private static void changeInterval(ServerPlayer player, int delta) {
        TaxData tax = TaxData.get(player.getServer());
        tax.setIntervalDays(tax.getIntervalDays() + delta);
        openTax(player);
    }

    private static void shiftNext(ServerPlayer player, long millis) {
        TaxData.get(player.getServer()).shiftNext(millis);
        openTax(player);
    }

    // --- Botones +/- reutilizados por los otros menús de administración ---

    static net.minecraft.world.item.ItemStack plus(String label) {
        return MenuItems.icon(Items.LIME_DYE, label, ChatFormatting.GREEN);
    }

    static net.minecraft.world.item.ItemStack minus(String label) {
        return MenuItems.icon(Items.RED_DYE, label, ChatFormatting.RED);
    }
}
