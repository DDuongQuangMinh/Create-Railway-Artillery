package com.dduongquangminh.railway_artillery;

import com.dduongquangminh.railway_artillery.config.RailwayArtilleryConfig;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMovementBehaviour;
import com.dduongquangminh.railway_artillery.network.ModNetwork;
import com.dduongquangminh.railway_artillery.registry.*;
import com.mojang.logging.LogUtils;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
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
        ModCreativeTabs.register(modEventBus);

        context.registerConfig(ModConfig.Type.COMMON, RailwayArtilleryConfig.SPEC);

        modEventBus.addListener(this::commonSetup);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModNetwork.register();
            MovementBehaviour.REGISTRY.register(
                    ModBlocks.TRAIN_CANNON_MOUNT.get(),
                    new TrainCannonMovementBehaviour()
            );
        });
    }
}