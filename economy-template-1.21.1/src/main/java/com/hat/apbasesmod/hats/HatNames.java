package com.hat.apbasesmod.hats;

import java.util.Locale;

import com.hat.apbasesmod.APBasesMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Easter eggs de sombreros, según el nombre que se le pone a un mob con una etiqueta:
 *  - "li": sombrero cónico de paja.
 *  - "hat": sombrero de copa. Cada etiqueta "hat" sobre el mismo mob lo agranda y, a la quinta,
 *    el mob pasa a llamarse "hot", se pone rojo y el sombrero vuelve a ser pequeño, ahora blanco con lazo negro.
 *
 * El tamaño se guarda escondido dentro del propio nombre (en el dato "insertion" del texto, que no se ve).
 * Así Minecraft lo guarda en el mundo y se lo manda a los clientes solo. Además, escribir "hot" en un yunque
 * no activa nada, porque ese nombre no trae el dato.
 */
@EventBusSubscriber(modid = APBasesMod.MODID)
public final class HatNames {
    public static final int HOT_STAGE = 5;

    private static final String HAT = "hat";
    private static final String LI = "li";
    private static final String STAGE_PREFIX = APBasesMod.MODID + ":hat:";

    private HatNames() {}

    private static boolean is(Component name, String expected) {
        return name != null && name.getString().trim().toLowerCase(Locale.ROOT).equals(expected);
    }

    public static boolean isLi(Component name) {
        return is(name, LI);
    }

    /** Tamaño del sombrero de copa: 0 = no lleva, de 1 a 4 va creciendo, 5 = "hot". */
    public static int stage(Component name) {
        if (name == null) {
            return 0;
        }
        String hidden = name.getStyle().getInsertion();
        if (hidden != null && hidden.startsWith(STAGE_PREFIX)) {
            char digit = hidden.charAt(hidden.length() - 1);
            return digit >= '1' && digit <= '0' + HOT_STAGE ? digit - '0' : 1;
        }
        return is(name, HAT) ? 1 : 0; // nombre puesto de otra forma, por ejemplo con /summon
    }

    public static boolean isHot(Component name) {
        return stage(name) == HOT_STAGE;
    }

    private static Component nameFor(int stage) {
        boolean hot = stage == HOT_STAGE;
        return Component.literal(hot ? "hot" : HAT).withStyle(style -> {
            style = style.withInsertion(STAGE_PREFIX + stage);
            return hot ? style.withColor(ChatFormatting.RED) : style;
        });
    }

    @SubscribeEvent
    public static void onUseNameTag(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!(event.getLevel() instanceof ServerLevel level) || !stack.is(Items.NAME_TAG)
                || !is(stack.get(DataComponents.CUSTOM_NAME), HAT)
                || !(event.getTarget() instanceof Mob mob) || !mob.isAlive()) {
            return;
        }
        int before = stage(mob.getCustomName());
        int now = before >= HOT_STAGE ? 1 : before + 1; // otra etiqueta sobre un "hot": vuelve a empezar

        // Se hace lo mismo que la etiqueta de Minecraft, pero con el nombre que lleva el dato escondido.
        mob.setCustomName(nameFor(now));
        mob.setPersistenceRequired();
        stack.consume(1, event.getEntity());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        if (now == HOT_STAGE) {
            level.playSound(null, mob.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.FLAME, mob.getX(), mob.getY(0.5), mob.getZ(), 40, 0.4, 0.4, 0.4, 0.05);
        } else if (now > 1) {
            level.playSound(null, mob.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 1.0F, 0.6F + now * 0.2F);
        }
    }
}
