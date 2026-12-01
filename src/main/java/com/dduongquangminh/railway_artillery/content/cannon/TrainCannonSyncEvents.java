package com.dduongquangminh.railway_artillery.content.cannon;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RailwayArtillery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class TrainCannonSyncEvents {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.isClientSide) {
            return;
        }

        for (TrainMountedCannonEntity cannon : TrainCannonTracker.getServerCannons()) {
            if (cannon.isRemoved() || cannon.level() != event.level) {
                continue;
            }
            CarriageContraptionEntity parent = cannon.getParentCarriage();
            if (parent != null && !parent.isRemoved()) {
                cannon.syncToParentCarriage(parent);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        if (event.getEntity() instanceof CarriageContraptionEntity carriage) {
            TrainCannonTracker.flushAndDiscardAllForCarriage(carriage);
        }
    }
}