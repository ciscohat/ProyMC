package com.hat.apbasesmod.economy;

import com.hat.apbasesmod.APBasesMod;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Revisa cada 30 segundos si llegó la hora de cobrar el impuesto. */
@EventBusSubscriber(modid = APBasesMod.MODID)
public class TaxCollector {
    private static final int CHECK_EVERY_TICKS = 20 * 30;
    private static int ticks = 0;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (++ticks < CHECK_EVERY_TICKS) {
            return;
        }
        ticks = 0;

        MinecraftServer server = event.getServer();
        TaxData tax = TaxData.get(server);
        if (tax.isEnabled() && System.currentTimeMillis() >= tax.getNextCollection()) {
            long total = tax.collect(server);
            APBasesMod.LOGGER.info("Impuesto cobrado: {} monedas en total", total);
        }
    }
}
