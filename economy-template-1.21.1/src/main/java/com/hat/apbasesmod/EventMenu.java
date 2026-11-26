package com.hat.apbasesmod;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Menú de eventos (cofre de 6 filas): lista los eventos con su estado y premios. */
public class EventMenu extends ChestMenu {
    private static final int ROWS = 6;
    private static final int SIZE = ROWS * 9;

    private static final int SLOT_INFO = 4;
    private static final int SLOT_BACK = 45;
    private static final int BODY_START = 18;
    private static final int BODY_END = 44; // inclusive

    private EventMenu(int containerId, Inventory playerInventory, SimpleContainer container) {
        super(MenuType.GENERIC_9x6, containerId, playerInventory, container, ROWS);
    }

    public static void open(ServerPlayer player) {
        SimpleContainer contents = buildContents(player);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new EventMenu(id, inventory, contents),
                Component.literal("Eventos")));
    }

    private static SimpleContainer buildContents(ServerPlayer player) {
        EventsData data = EventsData.get(player.getServer());
        boolean op = player.hasPermissions(2);

        SimpleContainer container = new SimpleContainer(SIZE);
        MenuItems.fill(container);

        container.setItem(SLOT_BACK, MenuItems.icon(Items.ARROW, "Volver", ChatFormatting.WHITE,
                "Regresar al menú principal"));

        int slot = BODY_START;
        int activeCount = 0;
        for (ServerEvent e : data.all()) {
            if (e.isActive()) {
                activeCount++;
            }
            // Los inactivos solo se ven si sos operador.
            if ((!e.isActive() && !op) || slot > BODY_END) {
                continue;
            }
            String[] lore = e.infoLines().toArray(new String[0]);
            container.setItem(slot++, MenuItems.icon(
                    e.isActive() ? Items.FIREWORK_ROCKET : Items.GRAY_DYE,
                    e.getName(),
                    e.isActive() ? ChatFormatting.GREEN : ChatFormatting.GRAY,
                    lore));
        }

        if (slot == BODY_START) {
            container.setItem(22, MenuItems.icon(Items.BARRIER, "No hay eventos", ChatFormatting.GRAY,
                    "Volvé más tarde."));
        }

        if (op) {
            container.setItem(SLOT_INFO, MenuItems.icon(Items.NETHER_STAR, "Eventos", ChatFormatting.AQUA,
                    "Eventos activos: " + activeCount,
                    "Gestión: /event create, delete, describe,",
                    "start, stop, prize y award"));
        } else {
            container.setItem(SLOT_INFO, MenuItems.icon(Items.NETHER_STAR, "Eventos", ChatFormatting.AQUA,
                    "Eventos activos: " + activeCount));
        }
        return container;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (clickType == ClickType.PICKUP && slotId == SLOT_BACK && player instanceof ServerPlayer serverPlayer) {
            InfoMenu.open(serverPlayer);
        }
        if (player.containerMenu == this) {
            sendAllDataToRemote();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
