package com.hat.apbasesmod.client.hats;

import com.hat.apbasesmod.APBasesMod;
import com.hat.apbasesmod.hats.HatNames;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * Pone rojo todo el mob "hot", incluidas las capas que no son su cuerpo (lana, ropa de aldeano...).
 * Mientras se lo dibuja, el cliente cree que acaba de recibir un golpe, y Minecraft lo tiñe solo.
 */
@EventBusSubscriber(modid = APBasesMod.MODID, value = Dist.CLIENT)
public final class HotTint {
    private static LivingEntity tinted;
    private static int realHurtTime;

    private HotTint() {}

    // LOWEST: si otro mod cancela el dibujo, este evento no llega y no queda nada por deshacer.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeRender(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Mob && HatNames.isHot(entity.getCustomName())) {
            tinted = entity;
            realHurtTime = entity.hurtTime;
            entity.hurtTime = Math.max(1, realHurtTime);
        }
    }

    @SubscribeEvent
    public static void afterRender(RenderLivingEvent.Post<?, ?> event) {
        if (event.getEntity() == tinted) {
            tinted.hurtTime = realHurtTime;
            tinted = null;
        }
    }
}
