package com.hat.apbasesmod.profile;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.hat.apbasesmod.APBasesMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Datos del perfil de cada jugador que no pertenecen a otro sistema: raza y Favores del arquitecto. */
public class ProfilesData extends SavedData {
    private static final String NAME = APBasesMod.MODID + "_profiles";

    private record Profile(String race, long favors) {}

    private static final Profile EMPTY = new Profile("", 0);

    private final Map<UUID, Profile> profiles = new HashMap<>();

    public static ProfilesData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ProfilesData::new, ProfilesData::load, null), NAME);
    }

    private Profile of(UUID player) {
        return profiles.getOrDefault(player, EMPTY);
    }

    /** Raza del jugador, o "" si todavía no tiene. */
    public String getRace(UUID player) {
        return of(player).race();
    }

    public void setRace(UUID player, String race) {
        profiles.put(player, new Profile(race, of(player).favors()));
        setDirty();
    }

    public long getFavors(UUID player) {
        return of(player).favors();
    }

    /** Nunca baja de 0. */
    public void setFavors(UUID player, long favors) {
        profiles.put(player, new Profile(of(player).race(), Math.max(0, favors)));
        setDirty();
    }

    // --- Persistencia ---

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        profiles.forEach((uuid, profile) -> {
            CompoundTag pt = new CompoundTag();
            pt.putString("race", profile.race());
            pt.putLong("favors", profile.favors());
            tag.put(uuid.toString(), pt);
        });
        return tag;
    }

    public static ProfilesData load(CompoundTag tag, HolderLookup.Provider registries) {
        ProfilesData data = new ProfilesData();
        for (String key : tag.getAllKeys()) {
            CompoundTag pt = tag.getCompound(key);
            data.profiles.put(UUID.fromString(key), new Profile(pt.getString("race"), pt.getLong("favors")));
        }
        return data;
    }
}
