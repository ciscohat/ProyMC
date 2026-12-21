package com.hat.apbasesmod.menu;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * Menú con forma de cofre armado en el servidor: cada slot puede tener un ícono y una acción al hacer clic.
 * Los ítems no se pueden sacar ni mover. Todos los menús del mod usan esta clase:
 *
 * <pre>
 *   ModMenu.builder(3, "Título", MiMenu::open)
 *       .link(11, icono, OtroMenu::open)                    // clic -> abre otro menú
 *       .button(13, icono, (player, click) -> { ... })      // clic -> acción (click dice si fue con Shift)
 *       .open(player);
 * </pre>
 */
public class ModMenu extends ChestMenu {

    /** Qué pasa al hacer clic en un slot. click es PICKUP (clic normal) o QUICK_MOVE (Shift + clic). */
    @FunctionalInterface
    public interface Action {
        void run(ServerPlayer player, ClickType click);
    }

    private final int size;
    private final Map<Integer, Action> actions;
    private final Consumer<ServerPlayer> reopen;
    private final boolean opOnly;

    private ModMenu(MenuType<?> type, int containerId, Inventory playerInventory, SimpleContainer container,
                    int rows, Map<Integer, Action> actions, Consumer<ServerPlayer> reopen, boolean opOnly) {
        super(type, containerId, playerInventory, container, rows);
        this.size = rows * 9;
        this.actions = actions;
        this.reopen = reopen;
        this.opOnly = opOnly;
    }

    /** Cómo volver a abrir este mismo menú (lo usa /refresh). */
    public Consumer<ServerPlayer> reopener() {
        return reopen;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        // No se llama a super.clicked: así ningún ítem se puede agarrar ni mover.
        if ((clickType == ClickType.PICKUP || clickType == ClickType.QUICK_MOVE)
                && slotId >= 0 && slotId < size
                && player instanceof ServerPlayer serverPlayer) {
            Action action = actions.get(slotId);
            if (action != null) {
                // El permiso se vuelve a comprobar en cada clic: si le sacaron el OP con el menú abierto, no sirve.
                if (opOnly && !serverPlayer.hasPermissions(2)) {
                    serverPlayer.closeContainer();
                    serverPlayer.sendSystemMessage(Component.literal("No tienes permiso.").withStyle(ChatFormatting.RED));
                    return;
                }
                action.run(serverPlayer, clickType);
            }
        }
        // Si el menú sigue abierto, se reenvía su contenido para deshacer lo que el cliente haya "movido".
        if (player.containerMenu == this) {
            sendAllDataToRemote();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    // --- Constructor de menús ---

    public static Builder builder(int rows, String title, Consumer<ServerPlayer> reopen) {
        return new Builder(rows, title, reopen);
    }

    public static final class Builder {
        private final int rows;
        private final Component title;
        private final Consumer<ServerPlayer> reopen;
        private final SimpleContainer container;
        private final Map<Integer, Action> actions = new HashMap<>();
        private boolean opOnly = false;

        private Builder(int rows, String title, Consumer<ServerPlayer> reopen) {
            this.rows = Math.max(1, Math.min(6, rows));
            this.title = Component.literal(title);
            this.reopen = reopen;
            this.container = new SimpleContainer(this.rows * 9);
            MenuItems.fill(container);
        }

        public int size() {
            return rows * 9;
        }

        /** Ícono sin acción. */
        public Builder item(int slot, ItemStack stack) {
            container.setItem(slot, stack);
            return this;
        }

        /** Ícono con acción. */
        public Builder button(int slot, ItemStack stack, Action action) {
            container.setItem(slot, stack);
            actions.put(slot, action);
            return this;
        }

        /** Acción sin ícono propio: el slot se sigue viendo como parte del fondo. */
        public Builder hidden(int slot, Action action) {
            actions.put(slot, action);
            return this;
        }

        /** Ícono que abre otro menú. */
        public Builder link(int slot, ItemStack stack, Consumer<ServerPlayer> target) {
            return button(slot, stack, (player, click) -> target.accept(player));
        }

        /** Botón "Volver". */
        public Builder back(int slot, Consumer<ServerPlayer> target) {
            return link(slot, MenuItems.back(), target);
        }

        /** Solo operadores: cada clic comprueba el permiso. */
        public Builder opOnly() {
            this.opOnly = true;
            return this;
        }

        public void open(ServerPlayer player) {
            MenuType<?> type = switch (rows) {
                case 1 -> MenuType.GENERIC_9x1;
                case 2 -> MenuType.GENERIC_9x2;
                case 3 -> MenuType.GENERIC_9x3;
                case 4 -> MenuType.GENERIC_9x4;
                case 5 -> MenuType.GENERIC_9x5;
                default -> MenuType.GENERIC_9x6;
            };
            if (opOnly && !player.hasPermissions(2)) {
                player.sendSystemMessage(Component.literal("No tienes permiso.").withStyle(ChatFormatting.RED));
                return;
            }
            player.openMenu(new MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return title;
                }

                @Override
                public AbstractContainerMenu createMenu(int id, Inventory inventory, Player p) {
                    return new ModMenu(type, id, inventory, container, rows, actions, reopen, opOnly);
                }

                /**
                 * Al pasar de un menú a otro no se le ordena al cliente cerrar el anterior: el nuevo lo reemplaza.
                 * Si se cerrara, Minecraft volvería a capturar el mouse y lo dejaría en el centro de la pantalla.
                 */
                @Override
                public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                    return false;
                }
            });
        }
    }
}
