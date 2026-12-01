package com.dduongquangminh.railway_artillery.client;

import com.dduongquangminh.railway_artillery.content.cannon.TrainMountedCannonEntity;
import com.simibubi.create.content.contraptions.render.ContraptionVisual;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;

public class TrainCannonVisual extends ContraptionVisual<TrainMountedCannonEntity> {

    public TrainCannonVisual(
            VisualizationContext ctx,
            TrainMountedCannonEntity entity,
            float partialTick
    ) {
        super(ctx, entity, partialTick);
    }

    @Override
    protected void beginFrame(DynamicVisual.Context ctx) {
        CarriageContraptionEntity parent = entity.getParentCarriage();
        if (parent != null && !parent.isRemoved()) {
            entity.syncToParentCarriage(parent);
        }
        super.beginFrame(ctx);
    }
}