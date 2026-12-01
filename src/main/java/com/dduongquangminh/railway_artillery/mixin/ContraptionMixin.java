package com.dduongquangminh.railway_artillery.mixin;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.content.cannon.TrainCannonTracker;
import com.dduongquangminh.railway_artillery.content.mount.ITrainCannonCarrier;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonCaptureHelper;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMountBlock;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMountBlockEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;
import rbasamoyai.createbigcannons.cannons.autocannon.AutocannonBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock;

import java.util.Map;
import java.util.Queue;
import java.util.Set;

@Mixin(value = Contraption.class, remap = false)
public abstract class ContraptionMixin {

    @Inject(method = "moveBlock", at = @At("HEAD"), cancellable = true)
    private void railwayArtillery$skipCannonBlocksOnTrains(
            Level world,
            @Nullable Direction forcedDirection,
            Queue<BlockPos> frontier,
            Set<BlockPos> visited,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(this instanceof ITrainCannonCarrier)) {
            return;
        }

        BlockPos pos = frontier.peek();
        if (pos == null) {
            return;
        }

        Block block = world.getBlockState(pos).getBlock();
        if (block instanceof BigCannonBlock || block instanceof AutocannonBlock) {
            frontier.poll();
            visited.add(pos);
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "removeBlocksFromWorld", at = @At("TAIL"))
    private void railwayArtillery$afterRemoveBlocks(Level world, BlockPos offset, CallbackInfo ci) {
        if (world.isClientSide || !(this instanceof ITrainCannonCarrier carrier)) {
            return;
        }
        try {
            int count = carrier.railwayArtillery$getPendingCannons().size();
            if (count > 0) {
                RailwayArtillery.LOGGER.info("Removing {} captured cannon(s) from world", count);
            }
            for (AbstractMountedCannonContraption cannon : carrier.railwayArtillery$getPendingCannons()) {
                cannon.removeBlocksFromWorld(world, BlockPos.ZERO);
            }
            carrier.railwayArtillery$clearPendingCannons();
        } catch (Throwable t) {
            RailwayArtillery.LOGGER.error("Exception in ContraptionMixin.afterRemoveBlocks!", t);
        }
    }

    @Inject(method = "addBlocksToWorld", at = @At("HEAD"))
    private void railwayArtillery$beforeAddBlocks(Level world, StructureTransform transform, CallbackInfo ci) {
        if (world.isClientSide || !(this instanceof ITrainCannonCarrier)) {
            return;
        }
        Contraption self = (Contraption) (Object) this;
        if (self.entity instanceof CarriageContraptionEntity carriage) {
            TrainCannonTracker.flushAndDiscardAllForCarriage(carriage);
        }
    }

    @Inject(method = "addBlocksToWorld", at = @At("TAIL"))
    private void railwayArtillery$afterAddBlocks(Level world, StructureTransform transform, CallbackInfo ci) {
        if (world.isClientSide || !(this instanceof ITrainCannonCarrier)) {
            return;
        }
        try {
            Contraption self = (Contraption) (Object) this;
            for (Map.Entry<BlockPos, StructureBlockInfo> entry : self.getBlocks().entrySet()) {
                StructureBlockInfo info = entry.getValue();
                if (!(info.state().getBlock() instanceof TrainCannonMountBlock)) {
                    continue;
                }

                BlockPos newWorldMountPos = transform.apply(entry.getKey());
                BlockEntity placedBe = world.getBlockEntity(newWorldMountPos);

                CompoundTag mountNbt = info.nbt();
                if (placedBe instanceof TrainCannonMountBlockEntity mountBe && !mountBe.getCapturedCannonData().isEmpty()) {
                    mountNbt = mountBe.saveWithoutMetadata();
                }

                if (mountNbt != null) {
                    TrainCannonCaptureHelper.placeCapturedCannon(world, mountNbt, newWorldMountPos, transform);
                }

                if (placedBe instanceof TrainCannonMountBlockEntity mountBe) {
                    mountBe.clearCapturedCannon();
                }
            }
        } catch (Throwable t) {
            RailwayArtillery.LOGGER.error("Exception in ContraptionMixin.afterAddBlocks!", t);
        }
    }
}