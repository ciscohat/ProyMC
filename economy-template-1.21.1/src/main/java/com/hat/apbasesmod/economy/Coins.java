package com.hat.apbasesmod.economy;

import java.util.ArrayList;
import java.util.List;

import com.hat.apbasesmod.menu.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/* Valores de las monedas y utilidades para mover monedas entre inventario y banco. */
public final class Coins {
    public static final long COPPER_VALUE = 1;
    public static final long SILVER_VALUE = 5;
    public static final long GOLD_VALUE = 20;

    // Tope por comando de retiro (igual solo se entrega lo que entra en el inventario).
    public static final long MAX_WITHDRAW = 1_000_000;

    private Coins() {} // clase de utilidades: no se instancia (como una static class de C#)

    /* Valor de UNA moneda de este stack (0 si no es una moneda). */
    public static long unitValue(ItemStack stack) {
        Item item = stack.getItem();
        if (item == ModItems.COPPER_COIN.get()) return COPPER_VALUE;
        if (item == ModItems.SILVER_COIN.get()) return SILVER_VALUE;
        if (item == ModItems.GOLD_COIN.get()) return GOLD_VALUE;
        return 0;
    }

    /*
     * Expresa un monto con la menor cantidad de monedas: primero oro, lo que sobra en plata y el resto en cobre.
     * Ejemplo: 48 -> "2 de oro, 1 de plata, 3 de cobre".
     */
    public static String breakdown(long amount) {
        long gold = amount / GOLD_VALUE;
        long rest = amount % GOLD_VALUE;
        long silver = rest / SILVER_VALUE;
        long copper = rest % SILVER_VALUE / COPPER_VALUE;
        return gold + " de oro, " + silver + " de plata, " + copper + " de cobre";
    }

    /* Valor total de las monedas que el jugador lleva en el inventario (sin quitarlas). */
    public static long inventoryValue(ServerPlayer player) {
        Inventory inv = player.getInventory();
        long total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            total += unitValue(stack) * stack.getCount();
        }
        return total;
    }

    /* Quita todas las monedas del inventario y devuelve su valor total. */
    public static long takeAllCoins(ServerPlayer player) {
        Inventory inv = player.getInventory();
        long total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            long unit = unitValue(stack);
            if (unit > 0) {
                total += unit * stack.getCount();
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        return total;
    }

    /*
     * Quita del inventario monedas por exactamente `amount`. Si no hay cambio justo, usa una moneda más grande
     * y devuelve el vuelto. Si no alcanza el dinero o el vuelto no entra, no toca nada y devuelve false.
     */
    public static boolean takeExact(ServerPlayer player, long amount) {
        if (amount <= 0 || inventoryValue(player) < amount) {
            return false;
        }
        Inventory inv = player.getInventory();
        List<ItemStack> backup = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            backup.add(inv.getItem(i).copy());
        }

        // De mayor a menor: como cada moneda es múltiplo de la siguiente, si existe el pago justo, lo encuentra.
        long rest = amount;
        rest -= takeCoins(inv, ModItems.GOLD_COIN.get(), rest / GOLD_VALUE) * GOLD_VALUE;
        rest -= takeCoins(inv, ModItems.SILVER_COIN.get(), rest / SILVER_VALUE) * SILVER_VALUE;
        rest -= takeCoins(inv, ModItems.COPPER_COIN.get(), rest / COPPER_VALUE) * COPPER_VALUE;
        if (rest == 0) {
            return true;
        }

        // Falta una parte: se paga con la moneda más chica que la cubra y se devuelve la diferencia.
        long change = -1;
        if (rest < SILVER_VALUE && takeCoins(inv, ModItems.SILVER_COIN.get(), 1) == 1) {
            change = SILVER_VALUE - rest;
        } else if (takeCoins(inv, ModItems.GOLD_COIN.get(), 1) == 1) {
            change = GOLD_VALUE - rest;
        }
        if (change >= 0 && giveCoinsThatFit(player, change) == change) {
            return true;
        }
        for (int i = 0; i < backup.size(); i++) {
            inv.setItem(i, backup.get(i)); // el vuelto no entró: todo queda como estaba
        }
        return false;
    }

    /* Quita hasta `wanted` monedas de un tipo. Devuelve cuántas quitó. */
    private static long takeCoins(Inventory inv, Item coin, long wanted) {
        long taken = 0;
        for (int i = 0; i < inv.getContainerSize() && taken < wanted; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(coin)) {
                int n = (int) Math.min(stack.getCount(), wanted - taken);
                inv.removeItem(i, n);
                taken += n;
            }
        }
        return taken;
    }

    /*
     * Entrega hasta `amount` en monedas, pero SOLO lo que entra en el inventario: nada cae al suelo.
     * Va de mayor a menor valor (oro, plata, cobre) para entregar el máximo valor posible en el espacio libre.
     * Devuelve el valor realmente entregado (puede ser menor que `amount`, o 0 si no hay lugar).
     */
    public static long giveCoinsThatFit(ServerPlayer player, long amount) {
        Inventory inv = player.getInventory();

        long gold = giveThatFits(inv, ModItems.GOLD_COIN.get(), amount / GOLD_VALUE);
        long rest = amount - gold * GOLD_VALUE;

        long silver = giveThatFits(inv, ModItems.SILVER_COIN.get(), rest / SILVER_VALUE);
        rest -= silver * SILVER_VALUE;

        long copper = giveThatFits(inv, ModItems.COPPER_COIN.get(), rest / COPPER_VALUE);

        return gold * GOLD_VALUE + silver * SILVER_VALUE + copper * COPPER_VALUE;
    }

    /* Mete hasta `wanted` unidades del ítem en el inventario principal. Devuelve cuántas entraron. */
    private static long giveThatFits(Inventory inv, Item item, long wanted) {
        if (wanted <= 0) {
            return 0;
        }
        ItemStack template = new ItemStack(item);
        int maxStack = template.getMaxStackSize();

        // Espacio disponible: huecos vacíos + lo que falta para completar stacks iguales ya existentes.
        long room = 0;
        for (ItemStack s : inv.items) {
            if (s.isEmpty()) {
                room += maxStack;
            } else if (ItemStack.isSameItemSameComponents(s, template)) {
                room += maxStack - s.getCount();
            }
        }

        long toGive = Math.min(wanted, room);
        long given = 0;
        while (given < toGive) {
            int chunk = (int) Math.min(toGive - given, maxStack);
            ItemStack stack = new ItemStack(item, chunk);
            inv.add(stack);                     // add() descuenta del stack lo que logró meter
            given += chunk - stack.getCount();
            if (!stack.isEmpty()) {
                break; // no debería pasar (ya calculamos el espacio), pero nunca tiramos nada al suelo
            }
        }
        return given;
    }
}
