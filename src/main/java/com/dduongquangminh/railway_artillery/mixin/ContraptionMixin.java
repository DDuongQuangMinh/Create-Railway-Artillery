package com.dduongquangminh.railway_artillery.mixin;

import com.dduongquangminh.railway_artillery.content.mount.ITrainCannonCarrier;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonCaptureHelper;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMountBlock;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMountBlockEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;

import java.util.Map;

@Mixin(value = Contraption.class, remap = false)
public abstract class ContraptionMixin {

    @Inject(method = "removeBlocksFromWorld", at = @At("TAIL"))
    private void railwayArtillery$afterRemoveBlocks(Level world, BlockPos offset, CallbackInfo ci) {
        if (world.isClientSide || !(this instanceof ITrainCannonCarrier carrier)) {
            return;
        }

        for (AbstractMountedCannonContraption cannon : carrier.railwayArtillery$getPendingCannons()) {
            cannon.removeBlocksFromWorld(world, BlockPos.ZERO);
        }
        carrier.railwayArtillery$clearPendingCannons();
    }

    @Inject(method = "addBlocksToWorld", at = @At("TAIL"))
    private void railwayArtillery$afterAddBlocks(Level world, StructureTransform transform, CallbackInfo ci) {
        if (world.isClientSide || !(this instanceof ITrainCannonCarrier)) {
            return;
        }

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
    }
}