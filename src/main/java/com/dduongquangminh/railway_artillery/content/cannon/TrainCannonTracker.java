package com.dduongquangminh.railway_artillery.content.cannon;

import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMountBlockEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class TrainCannonTracker {
    public record MountKey(int carriageId, BlockPos localMountPos) {}

    private static final Map<MountKey, TrainMountedCannonEntity> SERVER_CANNONS = new ConcurrentHashMap<>();
    private static final Map<MountKey, TrainMountedCannonEntity> CLIENT_CANNONS = new ConcurrentHashMap<>();

    private TrainCannonTracker() {}

    private static Map<MountKey, TrainMountedCannonEntity> mapFor(Level level) {
        return level.isClientSide ? CLIENT_CANNONS : SERVER_CANNONS;
    }

    // Add these two methods inside TrainCannonTracker
    public static java.util.Collection<TrainMountedCannonEntity> getServerCannons() {
        return SERVER_CANNONS.values();
    }

    public static java.util.Collection<TrainMountedCannonEntity> getClientCannons() {
        return CLIENT_CANNONS.values();
    }

    public static void register(TrainMountedCannonEntity entity) {
        int parentId = entity.getParentCarriageId();
        if (parentId < 0) return;
        mapFor(entity.level()).put(new MountKey(parentId, entity.getLocalMountPos()), entity);
    }

    public static void unregister(TrainMountedCannonEntity entity) {
        int parentId = entity.getParentCarriageId();
        if (parentId < 0) return;
        MountKey key = new MountKey(parentId, entity.getLocalMountPos());
        mapFor(entity.level()).remove(key, entity);
    }

    @Nullable
    public static TrainMountedCannonEntity get(Level level, int carriageId, BlockPos localMountPos) {
        TrainMountedCannonEntity entity = mapFor(level).get(new MountKey(carriageId, localMountPos));
        if (entity != null && (entity.isRemoved() || entity.level() != level)) {
            mapFor(level).remove(new MountKey(carriageId, localMountPos), entity);
            return null;
        }
        return entity;
    }

    public static void flushAndDiscardAllForCarriage(CarriageContraptionEntity carriage) {
        Level level = carriage.level();
        int carriageId = carriage.getId();
        Map<MountKey, TrainMountedCannonEntity> map = mapFor(level);

        List<MountKey> matchingKeys = new ArrayList<>();
        for (MountKey key : map.keySet()) {
            if (key.carriageId() == carriageId) {
                matchingKeys.add(key);
            }
        }

        Contraption contraption = carriage.getContraption();
        for (MountKey key : matchingKeys) {
            TrainMountedCannonEntity cannonEntity = map.remove(key);
            if (cannonEntity == null) continue;

            if (!level.isClientSide && contraption != null && cannonEntity.getContraption() != null) {
                StructureBlockInfo info = contraption.getBlocks().get(key.localMountPos());
                if (info != null) {
                    CompoundTag mountNbt = info.nbt() != null ? info.nbt().copy() : new CompoundTag();
                    mountNbt.put(
                            TrainCannonMountBlockEntity.TAG_CANNON_DATA,
                            cannonEntity.getContraption().writeNBT(false)
                    );
                    mountNbt.putInt(
                            TrainCannonMountBlockEntity.TAG_CANNON_Y_OFFSET,
                            cannonEntity.getCannonYOffset()
                    );
                    mountNbt.putFloat(TrainCannonMountBlockEntity.TAG_TURRET_YAW, cannonEntity.getTurretYaw());
                    mountNbt.putFloat(TrainCannonMountBlockEntity.TAG_TURRET_PITCH, cannonEntity.getTurretPitch());
                    contraption.getBlocks().put(
                            key.localMountPos(),
                            new StructureBlockInfo(info.pos(), info.state(), mountNbt)
                    );
                }
            }

            if (!cannonEntity.isRemoved()) {
                cannonEntity.discard();
            }
        }
    }
}