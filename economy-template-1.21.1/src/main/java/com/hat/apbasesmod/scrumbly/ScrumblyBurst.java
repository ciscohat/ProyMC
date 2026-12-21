package com.hat.apbasesmod.scrumbly;

import com.hat.apbasesmod.APBasesMod;
import com.hat.apbasesmod.client.scrumbly.ScrumblyFirework;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Mensaje servidor -> cliente: "este mob acaba de explotar, dibuja su cara con fuegos artificiales". */
public record ScrumblyBurst(int entityId) implements CustomPacketPayload {
    public static final Type<ScrumblyBurst> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(APBasesMod.MODID, "scrumbly_burst"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ScrumblyBurst> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, ScrumblyBurst::entityId, ScrumblyBurst::new);

    @Override
    public Type<ScrumblyBurst> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = APBasesMod.MODID)
    public static class Registration {
        @SubscribeEvent
        public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
            // ScrumblyFirework solo existe en el cliente: la lambda la carga recién al recibir el mensaje.
            event.registrar("1").playToClient(TYPE, CODEC,
                    (burst, context) -> ScrumblyFirework.explode(burst.entityId()));
        }
    }
}
