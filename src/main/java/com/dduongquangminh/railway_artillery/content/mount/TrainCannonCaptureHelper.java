package com.dduongquangminh.railway_artillery.content.mount;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.MountedAutocannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.MountedBigCannonContraption;
import rbasamoyai.createbigcannons.cannons.autocannon.AutocannonBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock;

public final class TrainCannonCaptureHelper {

    public record CaptureResult(AbstractMountedCannonContraption cannon, int yOffset) {}

    private TrainCannonCaptureHelper() {}

    @Nullable
    public static CaptureResult tryCaptureCannon(Level level, BlockPos worldMountPos) {
        // Check directly on top of the mount (+1) first, then standard CBC mount height (+2)
        for (int yOffset : new int[]{1, 2}) {
            BlockPos startPos = worldMountPos.above(yOffset);
            AbstractMountedCannonContraption contraption = createCannonContraptionFor(level.getBlockState(startPos));
            if (contraption == null) {
                continue;
            }

            try {
                if (contraption.assemble(level, startPos) && !contraption.getBlocks().isEmpty()) {
                    // Create 6.0.x requires MountedStorageManager to be initialized before writeNBT()
                    contraption.getStorage().initialize();

                    RailwayArtillery.LOGGER.info(
                            "Captured {} ({} blocks) at yOffset +{} above mount {}",
                            contraption.getClass().getSimpleName(),
                            contraption.getBlocks().size(),
                            yOffset,
                            worldMountPos
                    );
                    return new CaptureResult(contraption, yOffset);
                }
            } catch (AssemblyException e) {
                RailwayArtillery.LOGGER.warn(
                        "Could not assemble cannon at {} above train mount {}: {}",
                        startPos, worldMountPos, e.component.getString()
                );
            }
        }
        return null;
    }

    @Nullable
    private static AbstractMountedCannonContraption createCannonContraptionFor(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof BigCannonBlock) {
            return new MountedBigCannonContraption();
        }
        if (block instanceof AutocannonBlock) {
            return new MountedAutocannonContraption();
        }
        return null;
    }

    public static void placeCapturedCannon(
            Level level,
            CompoundTag mountNbt,
            BlockPos newWorldMountPos,
            StructureTransform carriageTransform
    ) {
        if (!mountNbt.contains(TrainCannonMountBlockEntity.TAG_CANNON_DATA)) {
            return;
        }

        CompoundTag cannonTag = mountNbt.getCompound(TrainCannonMountBlockEntity.TAG_CANNON_DATA);
        if (cannonTag.isEmpty()) {
            return;
        }

        int yOffset = mountNbt.contains(TrainCannonMountBlockEntity.TAG_CANNON_Y_OFFSET)
                ? mountNbt.getInt(TrainCannonMountBlockEntity.TAG_CANNON_Y_OFFSET)
                : 1;

        Contraption cannon = Contraption.fromNBT(level, cannonTag, false);
        if (cannon == null) {
            RailwayArtillery.LOGGER.error("Failed to deserialize captured cannon at {}", newWorldMountPos);
            return;
        }

        BlockPos newCannonAnchor = newWorldMountPos.above(yOffset);
        StructureTransform cannonTransform = new StructureTransform(
                newCannonAnchor,
                carriageTransform.rotationAxis,
                carriageTransform.rotation,
                carriageTransform.mirror
        );

        cannon.addBlocksToWorld(level, cannonTransform);
        RailwayArtillery.LOGGER.info(
                "Restored captured cannon ({} blocks) at {} (rotation={})",
                cannon.getBlocks().size(), newCannonAnchor, carriageTransform.rotation
        );
    }
}