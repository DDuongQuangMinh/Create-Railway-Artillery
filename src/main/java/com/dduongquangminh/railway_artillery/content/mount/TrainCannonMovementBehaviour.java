package com.dduongquangminh.railway_artillery.content.mount;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;

public class TrainCannonMovementBehaviour implements MovementBehaviour {

    @Override
    public boolean isActive(MovementContext context) {
        // Only activate when mounted on an actual Create train carriage
        return context.contraption.entity instanceof CarriageContraptionEntity;
    }

    @Override
    public void startMoving(MovementContext context) {
        if (!context.world.isClientSide && isActive(context)) {
            RailwayArtillery.LOGGER.info(
                    "TrainCannonMount activated on carriage at local pos {}", context.localPos
            );
        }
    }

    @Override
    public void tick(MovementContext context) {
        if (!isActive(context)) return;
        // Phase 2: ensure TrainMountedCannonEntity exists, sync transform, save state on unload
    }

    @Override
    public void stopMoving(MovementContext context) {
        if (!context.world.isClientSide && isActive(context)) {
            // Phase 2: serialize live child cannon state back into context.blockEntityData & discard entity
            RailwayArtillery.LOGGER.info(
                    "TrainCannonMount stopped at local pos {}", context.localPos
            );
        }
    }
}