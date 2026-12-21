package com.hat.apbasesmod.economy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.hat.apbasesmod.APBasesMod;
import com.hat.apbasesmod.events.EventTimes;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Impuesto sobre el saldo del banco: un porcentaje que se cobra cada cierta cantidad de días.
 * Lo configura un operador desde el menú de administración. Con 0 % está desactivado.
 * El cobro automático lo dispara TaxCollector.
 */
public class TaxData extends SavedData {
    private static final String NAME = APBasesMod.MODID + "_tax";
    public static final long DAY = 24L * 60 * 60 * 1000;

    private int percent = 0;          // 0 = sin impuesto
    private int intervalDays = 7;
    private long nextCollection = 0;  // milisegundos; 0 = sin programar

    public static TaxData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(TaxData::new, TaxData::load, null), NAME);
    }

    public int getPercent() { return percent; }
    public int getIntervalDays() { return intervalDays; }
    public long getNextCollection() { return nextCollection; }
    public boolean isEnabled() { return percent > 0 && nextCollection > 0; }

    public void setPercent(int value) {
        int old = percent;
        percent = Math.max(0, Math.min(100, value));
        // Al activarlo por primera vez se programa el primer cobro.
        if (old == 0 && percent > 0 && nextCollection == 0) {
            reschedule(System.currentTimeMillis());
        }
        setDirty();
    }

    public void setIntervalDays(int days) {
        intervalDays = Math.max(1, Math.min(365, days));
        setDirty();
    }

    /** Próximo cobro = ahora + intervalo. */
    public void reschedule(long now) {
        nextCollection = now + intervalDays * DAY;
        setDirty();
    }

    /** Corre el próximo cobro (por ejemplo, ±1 hora desde el menú). Nunca lo deja en el pasado. */
    public void shiftNext(long millis) {
        if (nextCollection == 0) {
            reschedule(System.currentTimeMillis());
        }
        nextCollection = Math.max(System.currentTimeMillis() + 60_000, nextCollection + millis);
        setDirty();
    }

    /** Cuánto se le cobraría a un saldo con el porcentaje actual. */
    public long taxFor(long balance) {
        return balance * percent / 100;
    }

    /** Texto para el botón "Impuesto" del banco. */
    public List<String> infoFor(long balance) {
        List<String> lines = new ArrayList<>();
        if (!isEnabled()) {
            lines.add("Ahora no hay impuesto.");
            return lines;
        }
        lines.add("Se cobra el " + percent + "% de tu saldo");
        lines.add("cada " + intervalDays + (intervalDays == 1 ? " día." : " días."));
        lines.add("");
        lines.add("Próximo cobro: " + EventTimes.formatDateTime(nextCollection));
        lines.add("Te cobrarán: " + taxFor(balance) + " monedas");
        lines.add("(según tu saldo actual: " + balance + ")");
        return lines;
    }

    /**
     * Cobra el impuesto a todos los saldos del banco y programa el siguiente cobro.
     * Devuelve el total recaudado.
     */
    public long collect(MinecraftServer server) {
        EconomyData economy = EconomyData.get(server);
        long total = 0;
        // Copia de las claves: se modifican saldos mientras se recorre.
        for (UUID player : new ArrayList<>(economy.balances().keySet())) {
            long tax = taxFor(economy.getBalance(player));
            if (tax > 0 && economy.remove(player, tax)) {
                total += tax;
                ServerPlayer online = server.getPlayerList().getPlayer(player);
                if (online != null) {
                    online.sendSystemMessage(Component.literal("Se cobró el impuesto: " + tax
                            + " monedas. Saldo: " + economy.getBalance(player)));
                }
            }
        }
        // Siguiente cobro: si el servidor estuvo apagado mucho tiempo, se cobra una sola vez y se salta al futuro.
        long now = System.currentTimeMillis();
        if (nextCollection == 0) {
            nextCollection = now;
        }
        while (nextCollection <= now) {
            nextCollection += intervalDays * DAY;
        }
        setDirty();
        return total;
    }

    // --- Persistencia ---

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("percent", percent);
        tag.putInt("intervalDays", intervalDays);
        tag.putLong("nextCollection", nextCollection);
        return tag;
    }

    public static TaxData load(CompoundTag tag, HolderLookup.Provider registries) {
        TaxData data = new TaxData();
        data.percent = tag.getInt("percent");
        data.intervalDays = Math.max(1, tag.getInt("intervalDays"));
        data.nextCollection = tag.getLong("nextCollection");
        return data;
    }
}
