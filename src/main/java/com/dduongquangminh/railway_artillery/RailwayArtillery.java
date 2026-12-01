package com.dduongquangminh.railway_artillery;

import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMovementBehaviour;
import com.dduongquangminh.railway_artillery.registry.ModBlockEntities;
import com.dduongquangminh.railway_artillery.registry.ModBlocks;
import com.dduongquangminh.railway_artillery.registry.ModEntities;
import com.dduongquangminh.railway_artillery.registry.ModItems;
import com.mojang.logging.LogUtils;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(RailwayArtillery.MOD_ID)
public class RailwayArtillery {
    public static final String MOD_ID = "railway_artillery";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RailwayArtillery(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();

        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModEntities.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // Create 6.0.x API (replaces Create 0.5.1's AllMovementBehaviours)
            MovementBehaviour.REGISTRY.register(
                    ModBlocks.TRAIN_CANNON_MOUNT.get(),
                    new TrainCannonMovementBehaviour()
            );
        });
    }
}