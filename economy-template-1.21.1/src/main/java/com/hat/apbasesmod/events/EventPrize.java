package com.hat.apbasesmod.events;

import net.minecraft.world.item.ItemStack;

/** Un premio de evento: una cantidad de monedas (al banco) o un ítem (al inventario). */
public class EventPrize {
    private final long coins;
    private final ItemStack item;

    public EventPrize(long coins, ItemStack item) {
        this.coins = coins;
        this.item = item.copy();
    }

    public static EventPrize ofCoins(long coins) {
        return new EventPrize(coins, ItemStack.EMPTY);
    }

    public static EventPrize ofItem(ItemStack item) {
        return new EventPrize(0, item);
    }

    public long getCoins() { return coins; }
    public ItemStack getItem() { return item.copy(); }
    public boolean isCoins() { return coins > 0; }
    public boolean isEmpty() { return coins <= 0 && item.isEmpty(); }

    /** Texto para mostrar: "500 monedas" o "3 x Manzana dorada". */
    public String describe() {
        if (isCoins()) {
            return coins + " monedas";
        }
        return item.getCount() + " x " + item.getHoverName().getString();
    }
}
