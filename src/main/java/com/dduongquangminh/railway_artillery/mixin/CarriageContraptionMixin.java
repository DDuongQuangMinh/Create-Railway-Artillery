package com.dduongquangminh.railway_artillery.mixin;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.content.mount.ITrainCannonCarrier;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonCaptureHelper;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMountBlock;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMountBlockEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.apache.commons.lang3.tuple.MutablePair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mixin(value = CarriageContraption.class, remap = false)
public abstract class CarriageContraptionMixin implements ITrainCannonCarrier {

    @Unique
    private final List<AbstractMountedCannonContraption> railwayArtillery$pendingCannons = new ArrayList<>();

    @Override
    public List<AbstractMountedCannonContraption> railwayArtillery$getPendingCannons() {
        return railwayArtillery$pendingCannons;
    }

    @Override
    public void railwayArtillery$clearPendingCannons() {
        railwayArtillery$pendingCannons.clear();
    }

    @Inject(method = "assemble", at = @At("RETURN"))
    private void railwayArtillery$afterAssemble(Level world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!Boolean.TRUE.equals(cir.getReturnValue()) || world.isClientSide) {
            return;
        }

        try {
            railwayArtillery$pendingCannons.clear();
            Contraption self = (Contraption) (Object) this;
            Map<BlockPos, StructureBlockInfo> blocks = self.getBlocks();

            List<BlockPos> mountLocalPositions = new ArrayList<>();
            for (Map.Entry<BlockPos, StructureBlockInfo> entry : blocks.entrySet()) {
                if (entry.getValue().state().getBlock() instanceof TrainCannonMountBlock) {
                    mountLocalPositions.add(entry.getKey());
                }
            }

            if (mountLocalPositions.isEmpty()) {
                return;
            }

            Set<BlockPos> excludedCarriageLocalPositions = new HashSet<>();

            for (BlockPos localMountPos : mountLocalPositions) {
                BlockPos worldMountPos = self.anchor.offset(localMountPos);
                TrainCannonCaptureHelper.CaptureResult result =
                        TrainCannonCaptureHelper.tryCaptureCannon(world, worldMountPos);

                if (result == null) {
                    continue;
                }

                AbstractMountedCannonContraption cannon = result.cannon();
                if (cannon.anchor == null) {
                    cannon.anchor = cannon.getStartPos() != null
                            ? cannon.getStartPos()
                            : worldMountPos.above(result.yOffset());
                }

                railwayArtillery$pendingCannons.add(cannon);

                for (BlockPos cannonLocalPos : cannon.getBlocks().keySet()) {
                    BlockPos worldBlockPos = cannon.anchor.offset(cannonLocalPos);
                    BlockPos carriageLocalPos = worldBlockPos.subtract(self.anchor);
                    if (!carriageLocalPos.equals(localMountPos)) {
                        excludedCarriageLocalPositions.add(carriageLocalPos);
                    }
                }

                StructureBlockInfo oldInfo = blocks.get(localMountPos);
                CompoundTag mountNbt = oldInfo.nbt() != null ? oldInfo.nbt().copy() : new CompoundTag();
                mountNbt.put(TrainCannonMountBlockEntity.TAG_CANNON_DATA, cannon.writeNBT(false));
                mountNbt.putInt(TrainCannonMountBlockEntity.TAG_CANNON_Y_OFFSET, result.yOffset());

                StructureBlockInfo updatedInfo = new StructureBlockInfo(oldInfo.pos(), oldInfo.state(), mountNbt);
                blocks.put(localMountPos, updatedInfo);

                for (MutablePair<StructureBlockInfo, MovementContext> actor : self.getActors()) {
                    if (actor.left.pos().equals(localMountPos)) {
                        actor.setLeft(updatedInfo);
                        break;
                    }
                }
            }

            if (!excludedCarriageLocalPositions.isEmpty()) {
                for (BlockPos excluded : excludedCarriageLocalPositions) {
                    blocks.remove(excluded);
                }
                self.getActors().removeIf(actor -> excludedCarriageLocalPositions.contains(actor.left.pos()));
            }

            RailwayArtillery.LOGGER.info(
                    "afterAssemble finished cleanly (pending cannons={}, carriage blocks={})",
                    railwayArtillery$pendingCannons.size(),
                    blocks.size()
            );
        } catch (Throwable t) {
            RailwayArtillery.LOGGER.error("Exception in CarriageContraptionMixin.afterAssemble!", t);
        }
    }
}