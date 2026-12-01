package com.dduongquangminh.railway_artillery.content.cannon;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.registry.ModBlocks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.cannon_control.ControlPitchContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;

public class TrainCannonController implements ControlPitchContraption {
    private static final ResourceLocation TYPE_ID =
            ResourceLocation.fromNamespaceAndPath(RailwayArtillery.MOD_ID, "train_cannon_mount");

    private final TrainMountedCannonEntity cannonEntity;

    public TrainCannonController(TrainMountedCannonEntity cannonEntity) {
        this.cannonEntity = cannonEntity;
    }

    @Override
    public boolean isAttachedTo(AbstractContraptionEntity entity) {
        CarriageContraptionEntity parent = cannonEntity.getParentCarriage();
        return entity == cannonEntity && parent != null && !parent.isRemoved();
    }

    @Override
    public void attach(PitchOrientedContraptionEntity entity) {
        // Attachment is managed by TrainCannonMovementBehaviour
    }

    @Override
    public void onStall() {
        // Trains handle stalling at the carriage level
    }

    @Override
    public void disassemble() {
        // Disassembly is handled cleanly by ContraptionMixin when the train disassembles at a station
    }

    @Override
    public Vec3 getDismountPositionForContraption(PitchOrientedContraptionEntity entity) {
        return entity.position().add(0, 1.0, 0);
    }

    @Override
    public BlockState getControllerState() {
        CarriageContraptionEntity parent = cannonEntity.getParentCarriage();
        if (parent != null && parent.getContraption() != null) {
            StructureBlockInfo info = parent.getContraption().getBlocks().get(cannonEntity.getLocalMountPos());
            if (info != null) {
                return info.state();
            }
        }
        return ModBlocks.TRAIN_CANNON_MOUNT.get().defaultBlockState();
    }

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }
}