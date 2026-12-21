package com.hat.apbasesmod.events;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import com.hat.apbasesmod.APBasesMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/** Todos los eventos del servidor, guardados dentro del mundo. */
public class EventsData extends SavedData {
    private static final String NAME = APBasesMod.MODID + "_events";

    // Clave: nombre en minúsculas (así "Pesca" y "pesca" son el mismo evento).
    // TreeMap mantiene las claves ordenadas alfabéticamente.
    private final Map<String, ServerEvent> events = new TreeMap<>();

    public static EventsData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(EventsData::new, EventsData::load, null), NAME);
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public ServerEvent find(String name) {
        return events.get(key(name));
    }

    public Collection<ServerEvent> all() {
        return Collections.unmodifiableCollection(events.values());
    }

    /** Crea un evento. Devuelve null si ya existe uno con ese nombre. */
    public ServerEvent create(String name) {
        if (events.containsKey(key(name))) {
            return null;
        }
        ServerEvent event = new ServerEvent(name);
        events.put(key(name), event);
        setDirty();
        return event;
    }

    public boolean delete(String name) {
        boolean removed = events.remove(key(name)) != null;
        if (removed) {
            setDirty();
        }
        return removed;
    }

    // Nota: cuando se modifica un ServerEvent desde afuera (descripción, premios, estado),
    // hay que llamar a setDirty() sobre este objeto para que el cambio se guarde.

    // --- Persistencia ---

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ServerEvent e : events.values()) {
            CompoundTag et = new CompoundTag();
            et.putString("name", e.getName());
            et.putString("title", e.getRawTitle());
            et.putString("description", e.getDescription());
            et.putBoolean("active", e.isActive());
            et.putLong("start", e.getStart());
            et.putInt("duration", e.getDurationMinutes());
            if (e.hasIcon()) {
                et.put("icon", e.getIcon().save(registries));
            }

            ListTag prizes = new ListTag();
            for (EventPrize p : e.getPrizes()) {
                CompoundTag pt = new CompoundTag();
                pt.putLong("coins", p.getCoins());
                if (!p.getItem().isEmpty()) {
                    pt.put("item", p.getItem().save(registries));
                }
                prizes.add(pt);
            }
            et.put("prizes", prizes);

            ListTag awarded = new ListTag();
            for (UUID player : e.getAwarded()) {
                awarded.add(NbtUtils.createUUID(player));
            }
            et.put("awarded", awarded);

            ListTag participants = new ListTag();
            for (UUID player : e.getParticipants()) {
                participants.add(NbtUtils.createUUID(player));
            }
            et.put("participants", participants);
            list.add(et);
        }
        tag.put("events", list);
        return tag;
    }

    public static EventsData load(CompoundTag tag, HolderLookup.Provider registries) {
        EventsData data = new EventsData();
        ListTag list = tag.getList("events", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag et = list.getCompound(i);
            ServerEvent e = new ServerEvent(et.getString("name"));
            e.setTitle(et.getString("title"));
            e.setDescription(et.getString("description"));
            e.setActive(et.getBoolean("active"));
            e.setStart(et.getLong("start"));
            // Los eventos guardados antes de existir la duración arrancan con la de por defecto.
            if (et.contains("duration")) {
                e.setDurationMinutes(et.getInt("duration"));
            }
            if (et.contains("icon")) {
                e.setIcon(ItemStack.parse(registries, et.get("icon")).orElse(ItemStack.EMPTY));
            }

            ListTag prizes = et.getList("prizes", Tag.TAG_COMPOUND);
            for (int j = 0; j < prizes.size(); j++) {
                CompoundTag pt = prizes.getCompound(j);
                ItemStack item = ItemStack.EMPTY;
                if (pt.contains("item")) {
                    item = ItemStack.parse(registries, pt.get("item")).orElse(ItemStack.EMPTY);
                }
                EventPrize prize = new EventPrize(pt.getLong("coins"), item);
                if (!prize.isEmpty()) {
                    e.addPrize(prize);
                }
            }

            // Los eventos guardados antes de esta versión no tienen "awarded": quedan sin entregas.
            ListTag awarded = et.getList("awarded", Tag.TAG_INT_ARRAY);
            for (int j = 0; j < awarded.size(); j++) {
                e.markAwarded(NbtUtils.loadUUID(awarded.get(j)));
            }
            ListTag participants = et.getList("participants", Tag.TAG_INT_ARRAY);
            for (int j = 0; j < participants.size(); j++) {
                e.join(NbtUtils.loadUUID(participants.get(j)));
            }
            data.events.put(key(e.getName()), e);
        }
        return data;
    }
}
