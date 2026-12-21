package com.hat.apbasesmod.entity;

import com.hat.apbasesmod.APBasesMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Entidades del mod. */
public final class ModEntities {
    private ModEntities() {}

    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, APBasesMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Banker>> BANKER = ENTITIES.register("banker",
            () -> EntityType.Builder.of(Banker::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)   // mismo tamaño que un aldeano
                    .eyeHeight(1.62F)
                    .clientTrackingRange(10)
                    .build("banker"));

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        modEventBus.addListener((EntityAttributeCreationEvent event) ->
                event.put(BANKER.get(), Banker.createAttributes().build()));
    }
}
