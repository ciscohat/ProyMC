package com.hat.apbasesmod.scrumbly;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import com.hat.apbasesmod.APBasesMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Easter egg: una etiqueta con el nombre "scrumbly" convierte a un mob de Minecraft en un cohete.
 * Con los mobs de este mod o de otros no hace nada: la etiqueta solo les pone el nombre.
 * Cuenta regresiva en la pantalla de quien usó la etiqueta, despegue y explosión con la cara del mob.
 *
 * Aquí está la parte del servidor. La inclinación y la cara las dibuja el cliente (paquete client.scrumbly).
 */
@EventBusSubscriber(modid = APBasesMod.MODID)
public final class ScrumblyLauncher {
    public static final String TRIGGER_NAME = "scrumbly";

    private static final int COUNTDOWN_SECONDS = 5;
    private static final int COUNTDOWN_TICKS = COUNTDOWN_SECONDS * 20;
    private static final int FLIGHT_TICKS = 40;       // unos 35 bloques de altura
    private static final double MAX_SPEED = 1.3;      // bloques por tick
    private static final String SAVED_STATE = APBasesMod.MODID + "_scrumbly";

    private static final List<Launch> LAUNCHES = new ArrayList<>();

    private ScrumblyLauncher() {}

    private static final class Launch {
        final Mob mob;
        final UUID player;
        int ticks = 0;

        Launch(Mob mob, UUID player) {
            this.mob = mob;
            this.player = player;
        }
    }

    public static boolean isTriggerName(Component name) {
        return name != null && name.getString().trim().equalsIgnoreCase(TRIGGER_NAME);
    }

    /** Solo los mobs de Minecraft; los de cualquier mod (incluido el banquero) quedan afuera. */
    public static boolean isVanilla(Mob mob) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace()
                .equals(ResourceLocation.DEFAULT_NAMESPACE);
    }

    // --- Inicio ---

    @SubscribeEvent
    public static void onUseNameTag(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.NAME_TAG) || !isTriggerName(stack.get(DataComponents.CUSTOM_NAME))
                || !(event.getTarget() instanceof Mob mob) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // No se puede lanzar a un mob de otro mod, ni a la mascota de otro jugador, ni dos veces al mismo mob.
        boolean someoneElsesPet = mob instanceof OwnableEntity pet
                && pet.getOwnerUUID() != null && !pet.getOwnerUUID().equals(player.getUUID());
        if (!mob.isAlive() || !isVanilla(mob) || someoneElsesPet || isLaunching(mob)) {
            return;
        }
        start(mob, player); // la etiqueta la gasta y le pone el nombre el propio Minecraft
    }

    private static boolean isLaunching(Mob mob) {
        return LAUNCHES.stream().anyMatch(launch -> launch.mob == mob);
    }

    private static void start(Mob mob, ServerPlayer player) {
        // Se recuerda cómo estaba, por si el servidor se apaga antes de la explosión (ver onJoinLevel).
        CompoundTag state = new CompoundTag();
        state.putBoolean("noAi", mob.isNoAi());
        state.putBoolean("noGravity", mob.isNoGravity());
        state.putBoolean("invulnerable", mob.isInvulnerable());
        mob.getPersistentData().put(SAVED_STATE, state);

        mob.ejectPassengers();
        mob.stopRiding();
        if (mob.isLeashed()) {
            mob.dropLeash(true, true);
        }
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setInvulnerable(true);
        mob.setCustomName(Component.literal(TRIGGER_NAME));
        LAUNCHES.add(new Launch(mob, player.getUUID()));
    }

    // --- Cuenta regresiva y vuelo ---

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        Iterator<Launch> it = LAUNCHES.iterator();
        while (it.hasNext()) {
            Launch launch = it.next();
            if (launch.mob.isRemoved() || !(launch.mob.level() instanceof ServerLevel level)) {
                it.remove();
            } else if (tick(launch, level)) {
                it.remove();
                explode(launch.mob, level);
            }
        }
    }

    /** Avanza un tick. Devuelve true cuando tiene que explotar. */
    private static boolean tick(Launch launch, ServerLevel level) {
        Mob mob = launch.mob;
        int t = launch.ticks++;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(launch.player);

        if (t < COUNTDOWN_TICKS) {
            if (t % 20 == 0 && player != null) {
                int left = COUNTDOWN_SECONDS - t / 20;
                ChatFormatting color = left > 3 ? ChatFormatting.GREEN : left > 1 ? ChatFormatting.YELLOW : ChatFormatting.RED;
                title(player, String.valueOf(left), color);
                player.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY(), mob.getZ(), 3, 0.2, 0.05, 0.2, 0.02);
            return false;
        }

        int flight = t - COUNTDOWN_TICKS;
        if (flight == 0) {
            if (player != null) {
                title(player, "¡DESPEGUE!", ChatFormatting.GOLD);
            }
            level.playSound(null, mob.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 3.0F, 0.8F);
        }
        double speed = Math.min(0.08 + flight * 0.045, MAX_SPEED);
        // Si hay un techo, explota ahí en lugar de atravesarlo.
        if (flight >= FLIGHT_TICKS || !level.noCollision(mob, mob.getBoundingBox().expandTowards(0, speed, 0))) {
            return true;
        }
        mob.setPos(mob.getX(), mob.getY() + speed, mob.getZ());
        level.sendParticles(ParticleTypes.FLAME, mob.getX(), mob.getY(), mob.getZ(), 6, 0.15, 0.1, 0.15, 0.02);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mob.getX(), mob.getY(), mob.getZ(), 2, 0.1, 0.1, 0.1, 0.01);
        return false;
    }

    private static void title(ServerPlayer player, String text, ChatFormatting color) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(0, 18, 4));
        player.connection.send(new ClientboundSetTitleTextPacket(
                Component.literal(text).withStyle(color, ChatFormatting.BOLD)));
    }

    private static void explode(Mob mob, ServerLevel level) {
        // El mensaje va antes de borrar al mob: el cliente lo necesita para leer su cara.
        PacketDistributor.sendToPlayersTrackingEntity(mob, new ScrumblyBurst(mob.getId()));
        level.playSound(null, mob.blockPosition(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.NEUTRAL, 6.0F, 1.0F);
        level.playSound(null, mob.blockPosition(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.NEUTRAL, 6.0F, 1.0F);
        mob.discard(); // desaparece sin soltar objetos y sin romper bloques
    }

    // --- Limpieza ---

    /** Un mob que quedó a medio lanzar (servidor apagado o zona descargada) vuelve a la normalidad al cargarse. */
    @SubscribeEvent
    public static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)
                || !mob.getPersistentData().contains(SAVED_STATE)) {
            return;
        }
        CompoundTag state = mob.getPersistentData().getCompound(SAVED_STATE);
        mob.setNoAi(state.getBoolean("noAi"));
        mob.setNoGravity(state.getBoolean("noGravity"));
        mob.setInvulnerable(state.getBoolean("invulnerable"));
        mob.getPersistentData().remove(SAVED_STATE);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAUNCHES.clear();
    }
}
