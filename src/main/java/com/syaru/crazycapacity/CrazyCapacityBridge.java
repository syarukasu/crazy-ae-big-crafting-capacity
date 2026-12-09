package com.syaru.crazycapacity;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("crazy_capacity_bridge")
public final class CrazyCapacityBridge {

    private static final AtomicLong CONFIG_REVISION = new AtomicLong();

    public CrazyCapacityBridge() {
        final var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        BridgeContent.register(modBus);
        modBus.addListener(this::commonSetup);
        for (final String id : List.of("advanced_quantum_engineering", "ae2_crafting_optimizer", "insaneae")) {
            ModList.get().getModContainerById(id).ifPresent(container -> {
                if (container instanceof net.minecraftforge.fml.javafmlmod.FMLModContainer javaMod) {
                    javaMod.getEventBus().addListener(this::configReloaded);
                }
            });
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(AcoV5CapacityBridge::registerCapacityProvider);
    }

    private void configReloaded(final ModConfigEvent.Reloading event) {
        CONFIG_REVISION.incrementAndGet();
    }

    public static long configRevision() {
        return CONFIG_REVISION.get();
    }
}
