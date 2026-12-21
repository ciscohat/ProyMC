package com.hat.apbasesmod.faction;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/** Una facción: id, nombre, dueño, estandarte, miembros, descripción y ubicación. */
public class Faction {
    public static final int MAX_DESCRIPTION = 120;

    /** Dónde está la base de la facción: dimensión ("minecraft:overworld") y posición del bloque. */
    public record Location(String dimension, BlockPos pos) {
        public String dimensionName() {
            return switch (dimension) {
                case "minecraft:overworld" -> "Mundo normal";
                case "minecraft:the_nether" -> "Nether";
                case "minecraft:the_end" -> "End";
                default -> dimension;
            };
        }

        public String coords() {
            return "X " + pos.getX() + ", Y " + pos.getY() + ", Z " + pos.getZ();
        }
    }

    private final long id;
    private String name;
    private UUID owner;
    private ItemStack banner;
    private final Set<UUID> members = new LinkedHashSet<>();
    private String description = "";
    private Location location; // null = sin ubicación

    public Faction(long id, String name, UUID owner, ItemStack banner) {
        this.id = id;
        this.name = name;
        this.owner = owner;
        this.banner = banner.copy();
        this.members.add(owner); // el dueño siempre es miembro
    }

    public long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public UUID getOwner() { return owner; }
    public boolean isOwner(UUID player) { return owner.equals(player); }

    /** Devuelve una copia: quien la reciba no puede alterar el estandarte guardado. */
    public ItemStack getBanner() { return banner.copy(); }
    public void setBanner(ItemStack banner) { this.banner = banner.copy(); }

    public Set<UUID> getMembers() { return Collections.unmodifiableSet(members); }
    public void addMember(UUID player) { members.add(player); }
    public void removeMember(UUID player) { members.remove(player); }

    public String getDescription() { return description; }
    public void setDescription(String description) {
        this.description = description.length() > MAX_DESCRIPTION
                ? description.substring(0, MAX_DESCRIPTION)
                : description;
    }

    public Location getLocation() { return location; }
    public void setLocation(Location location) { this.location = location; }

    /**
     * Toma un ítem de la mano y devuelve un estandarte "limpio" (mismo color y diseños, sin nombre
     * ni datos extra), o null si el ítem no es un estandarte.
     */
    public static ItemStack cleanBanner(ItemStack held) {
        if (held.isEmpty() || !(held.getItem() instanceof BannerItem)) {
            return null;
        }
        ItemStack clean = new ItemStack(held.getItem());
        BannerPatternLayers layers = held.get(DataComponents.BANNER_PATTERNS);
        if (layers != null) {
            clean.set(DataComponents.BANNER_PATTERNS, layers);
        }
        return clean;
    }
}
