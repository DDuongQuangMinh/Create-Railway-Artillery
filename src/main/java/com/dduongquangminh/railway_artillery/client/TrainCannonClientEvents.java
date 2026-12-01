package com.dduongquangminh.railway_artillery.client;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.content.cannon.TrainCannonTracker;
import com.dduongquangminh.railway_artillery.content.cannon.TrainMountedCannonEntity;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(
        modid = RailwayArtillery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = Dist.CLIENT
)
public class TrainCannonClientEvents {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            return;
        }

        var cannons = TrainCannonTracker.getClientCannons();
        for (TrainMountedCannonEntity cannon : cannons) {
            if (cannon.isRemoved() || cannon.level() != mc.level) {
                continue;
            }
            CarriageContraptionEntity parent = cannon.getParentCarriage();
            if (parent != null && !parent.isRemoved()) {
                cannon.syncToParentCarriage(parent);
            }
        }

        if (mc.level.getGameTime() % 20 == 0 && !cannons.isEmpty()) {
            for (TrainMountedCannonEntity cannon : cannons) {
                if (cannon.isRemoved() || cannon.level() != mc.level) {
                    continue;
                }
                CarriageContraptionEntity parent = cannon.getParentCarriage();
                RailwayArtillery.LOGGER.info(
                        "[ClientSync] cannonId={} parentId={} parentFound={} parentYaw={} cannonYaw={}",
                        cannon.getId(),
                        cannon.getParentCarriageId(),
                        parent != null,
                        parent != null ? String.format("%.1f", parent.yaw) : "N/A",
                        String.format("%.1f", cannon.yaw)
                );
            }
        }
    }
}