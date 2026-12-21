package com.hat.apbasesmod.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.hat.apbasesmod.events.EventCommands;
import com.hat.apbasesmod.events.EventsData;
import com.hat.apbasesmod.events.ServerEvent;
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

/**
 * Menú de eventos (cofre de 6 filas): lista los eventos con su ícono, estado y premios.
 * Un operador puede cambiar el ícono de un evento con Shift + clic sobre él,
 * llevando en la mano principal el ítem que quiere usar.
 */
public class EventMenu extends ChestMenu {
    private static final int ROWS = 6;
    private static final int SIZE = ROWS * 9;

    private static final int SLOT_INFO = 4;
    private static final int SLOT_BACK = 45;
    private static final int BODY_START = 18;
    private static final int BODY_END = 44; // inclusive

    // Qué evento hay en cada slot (para saber sobre cuál hizo clic el jugador).
    private final Map<Integer, String> eventBySlot;

    private EventMenu(int containerId, Inventory playerInventory, SimpleContainer container,
                      Map<Integer, String> eventBySlot) {
        super(MenuType.GENERIC_9x6, containerId, playerInventory, container, ROWS);
        this.eventBySlot = eventBySlot;
    }

    // Un "record" es una clase de datos inmutable en una línea (como un record de C# 9).
    private record Built(SimpleContainer container, Map<Integer, String> eventBySlot) {}

    public static void open(ServerPlayer player) {
        Built built = build(player);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new EventMenu(id, inventory, built.container(), built.eventBySlot()),
                Component.literal("Eventos")));
    }

    private static Built build(ServerPlayer player) {
        EventsData data = EventsData.get(player.getServer());
        boolean op = player.hasPermissions(2);

        SimpleContainer container = new SimpleContainer(SIZE);
        MenuItems.fill(container);
        Map<Integer, String> eventBySlot = new HashMap<>();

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

            List<String> lore = new ArrayList<>(e.infoLines());
            if (op) {
                lore.add("");
                lore.add("Shift + clic con un ítem en la mano");
                lore.add("para cambiar el ícono.");
            }

            // Si el operador eligió un ícono se usa ese; si no, el de por defecto según el estado.
            ItemStack base = e.hasIcon()
                    ? e.getIcon()
                    : new ItemStack(e.isActive() ? Items.FIREWORK_ROCKET : Items.GRAY_DYE);

            container.setItem(slot, MenuItems.icon(base, e.getName(),
                    e.isActive() ? ChatFormatting.GREEN : ChatFormatting.GRAY,
                    lore.toArray(new String[0])));
            eventBySlot.put(slot, e.getName());
            slot++;
        }

        if (slot == BODY_START) {
            container.setItem(22, MenuItems.icon(Items.BARRIER, "No hay eventos", ChatFormatting.GRAY,
                    "Volvé más tarde."));
        }

        if (op) {
            container.setItem(SLOT_INFO, MenuItems.icon(Items.NETHER_STAR, "Eventos", ChatFormatting.AQUA,
                    "Eventos activos: " + activeCount,
                    "Gestión: /event create, delete, describe,",
                    "icon, start, stop, prize y award"));
        } else {
            container.setItem(SLOT_INFO, MenuItems.icon(Items.NETHER_STAR, "Eventos", ChatFormatting.AQUA,
                    "Eventos activos: " + activeCount));
        }
        return new Built(container, eventBySlot);
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < SIZE && player instanceof ServerPlayer serverPlayer) {
            if (clickType == ClickType.PICKUP && slotId == SLOT_BACK) {
                InfoMenu.open(serverPlayer);
            } else if (clickType == ClickType.QUICK_MOVE && eventBySlot.containsKey(slotId)) {
                // Shift + clic sobre un evento: usa el ítem de la mano como ícono.
                EventCommands.setIconFromHand(serverPlayer, eventBySlot.get(slotId));
                open(serverPlayer); // reabre el menú con el ícono nuevo
            }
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
