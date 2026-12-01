package com.dduongquangminh.railway_artillery.client;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.registry.ModEntities;
import com.simibubi.create.content.contraptions.render.ContraptionEntityRenderer;
import com.simibubi.create.content.contraptions.render.ContraptionVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleEntityVisualizer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(
        modid = RailwayArtillery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public class ClientSetup {

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(
                ModEntities.TRAIN_MOUNTED_CANNON.get(),
                ContraptionEntityRenderer::new
        );
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            SimpleEntityVisualizer.builder(ModEntities.TRAIN_MOUNTED_CANNON.get())
                    .factory(TrainCannonVisual::new)
                    .skipVanillaRender(entity -> false)
                    .apply();
        });
    }
}