package com.hat.apbasesmod.client.scrumbly;

import java.util.Map;
import java.util.WeakHashMap;

import com.hat.apbasesmod.APBasesMod;
import com.hat.apbasesmod.scrumbly.ScrumblyLauncher;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Inclina 90 grados al mob "scrumbly", con la cara hacia el cielo, y lo hace temblar. */
@EventBusSubscriber(modid = APBasesMod.MODID, value = Dist.CLIENT)
public final class ScrumblyTilt {
    private static final float TILT_TICKS = 20.0F;

    // Desde qué tick se está inclinando cada mob (solo para animar la inclinación).
    private static final Map<LivingEntity, Integer> STARTED = new WeakHashMap<>();

    private ScrumblyTilt() {}

    /** En pleno lanzamiento: el servidor le puso el nombre y le apagó la inteligencia (los dos datos llegan al cliente). */
    private static boolean isLaunching(LivingEntity entity) {
        return entity instanceof Mob mob && mob.isNoAi() && ScrumblyLauncher.isVanilla(mob)
                && ScrumblyLauncher.isTriggerName(mob.getCustomName());
    }

    // LOWEST: si otro mod cancela el dibujo, este evento no llega y no queda un pushPose sin cerrar.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeRender(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        PoseStack pose = event.getPoseStack();
        if (!isLaunching(entity)) {
            return;
        }
        float partial = event.getPartialTick();
        float age = entity.tickCount + partial;
        float progress = Mth.clamp((age - STARTED.computeIfAbsent(entity, e -> e.tickCount)) / TILT_TICKS, 0.0F, 1.0F);
        float yaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        float middle = entity.getBbHeight() / 2.0F;

        pose.pushPose();
        pose.translate(Mth.sin(age * 2.7F) * 0.03F, middle, Mth.cos(age * 3.1F) * 0.03F);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F * (float) Mth.smoothstep(progress)));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0.0F, -middle, 0.0F);
    }

    @SubscribeEvent
    public static void afterRender(RenderLivingEvent.Post<?, ?> event) {
        if (isLaunching(event.getEntity())) {
            event.getPoseStack().popPose();
        }
    }
}
