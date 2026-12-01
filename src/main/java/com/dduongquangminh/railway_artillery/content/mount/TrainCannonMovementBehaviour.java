package com.dduongquangminh.railway_artillery.content.mount;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.content.cannon.TrainCannonTracker;
import com.dduongquangminh.railway_artillery.content.cannon.TrainMountedCannonEntity;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;

public class TrainCannonMovementBehaviour implements MovementBehaviour {

    @Override
    public boolean isActive(MovementContext context) {
        return context.contraption.entity instanceof CarriageContraptionEntity;
    }

    @Override
    public void tick(MovementContext context) {
        if (!(context.contraption.entity instanceof CarriageContraptionEntity carriage)) {
            return;
        }
        if (carriage.isRemoved()) {
            return;
        }

        TrainMountedCannonEntity cannonEntity =
                TrainCannonTracker.get(context.world, carriage.getId(), context.localPos);

        if (cannonEntity != null) {
            return; // Post-railway tick events + TrainCannonVisual keep transforms locked
        }

        if (context.world.isClientSide) {
            return;
        }

        // Server: spawn a live TrainMountedCannonEntity from the mount's stored NBT
        CompoundTag mountNbt = getMountNbt(context);
        if (mountNbt == null || !mountNbt.contains(TrainCannonMountBlockEntity.TAG_CANNON_DATA)) {
            return;
        }

        CompoundTag cannonTag = mountNbt.getCompound(TrainCannonMountBlockEntity.TAG_CANNON_DATA);
        if (cannonTag.isEmpty()) {
            return;
        }

        Contraption deserialized = Contraption.fromNBT(context.world, cannonTag, false);
        if (!(deserialized instanceof AbstractMountedCannonContraption cannonContraption)) {
            return;
        }

        int yOffset = mountNbt.contains(TrainCannonMountBlockEntity.TAG_CANNON_Y_OFFSET)
                ? mountNbt.getInt(TrainCannonMountBlockEntity.TAG_CANNON_Y_OFFSET)
                : 1;
        float turretYaw = mountNbt.getFloat(TrainCannonMountBlockEntity.TAG_TURRET_YAW);
        float turretPitch = mountNbt.getFloat(TrainCannonMountBlockEntity.TAG_TURRET_PITCH);

        TrainMountedCannonEntity spawned = TrainMountedCannonEntity.create(
                context.world,
                cannonContraption,
                carriage,
                context.localPos,
                yOffset,
                turretYaw,
                turretPitch
        );

        context.world.addFreshEntity(spawned);
        RailwayArtillery.LOGGER.info(
                "Spawned live TrainMountedCannonEntity (id={}) on carriage {} at local pos {}",
                spawned.getId(), carriage.getId(), context.localPos
        );
    }

    private CompoundTag getMountNbt(MovementContext context) {
        if (context.blockEntityData != null && !context.blockEntityData.isEmpty()) {
            return context.blockEntityData;
        }
        StructureBlockInfo info = context.contraption.getBlocks().get(context.localPos);
        return info != null ? info.nbt() : null;
    }
}