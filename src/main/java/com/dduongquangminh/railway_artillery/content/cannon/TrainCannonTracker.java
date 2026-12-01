package com.dduongquangminh.railway_artillery.content.cannon;

import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMountBlockEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TrainCannonTracker {
    private static final Map<Integer, TrainMountedCannonEntity> SERVER_CANNONS = new ConcurrentHashMap<>();
    private static final Map<Integer, TrainMountedCannonEntity> CLIENT_CANNONS = new ConcurrentHashMap<>();

    private TrainCannonTracker() {}

    private static Map<Integer, TrainMountedCannonEntity> mapFor(Level level) {
        return level.isClientSide ? CLIENT_CANNONS : SERVER_CANNONS;
    }

    public static void register(TrainMountedCannonEntity entity) {
        if (entity.getParentCarriageId() < 0) return;
        mapFor(entity.level()).put(entity.getId(), entity);
    }

    public static void unregister(TrainMountedCannonEntity entity) {
        mapFor(entity.level()).remove(entity.getId(), entity);
    }

    @Nullable
    public static TrainMountedCannonEntity get(Level level, int carriageId, BlockPos localMountPos) {
        Map<Integer, TrainMountedCannonEntity> map = mapFor(level);
        for (TrainMountedCannonEntity entity : map.values()) {
            if (entity == null || entity.isRemoved() || entity.level() != level) {
                continue;
            }
            if (entity.getParentCarriageId() == carriageId && entity.getLocalMountPos().equals(localMountPos)) {
                return entity;
            }
        }
        return null;
    }

    public static Collection<TrainMountedCannonEntity> getServerCannons() {
        return SERVER_CANNONS.values();
    }

    public static Collection<TrainMountedCannonEntity> getClientCannons() {
        return CLIENT_CANNONS.values();
    }

    /**
     * Returns the carriage a player is currently aboard—either seated in any Create Seat
     * (driver or passenger) or standing/walking directly on the carriage deck.
     */
    @Nullable
    public static CarriageContraptionEntity getBoardedCarriage(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        if (player.getVehicle() instanceof CarriageContraptionEntity seated && !seated.isRemoved()) {
            return seated;
        }

        AABB probe = player.getBoundingBox().inflate(0.6, 1.5, 0.6);
        List<CarriageContraptionEntity> nearby = player.level().getEntitiesOfClass(
                CarriageContraptionEntity.class,
                probe,
                c -> !c.isRemoved()
        );
        if (nearby.isEmpty()) {
            return null;
        }

        CarriageContraptionEntity closest = nearby.get(0);
        double bestDistSq = closest.distanceToSqr(player);
        for (int i = 1; i < nearby.size(); i++) {
            double distSq = nearby.get(i).distanceToSqr(player);
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                closest = nearby.get(i);
            }
        }
        return closest;
    }

    public static boolean isSameTrain(
            @Nullable CarriageContraptionEntity a,
            @Nullable CarriageContraptionEntity b
    ) {
        if (a == null || b == null) return false;
        if (a.getId() == b.getId()) return true;
        UUID idA = a.trainId;
        UUID idB = b.trainId;
        return idA != null && idA.equals(idB);
    }

    public static List<CarriageContraptionEntity> getTrainCarriages(CarriageContraptionEntity reference) {
        List<CarriageContraptionEntity> result = new ArrayList<>();
        if (reference == null || reference.isRemoved()) {
            return result;
        }
        if (reference.trainId == null) {
            result.add(reference);
            return result;
        }

        List<CarriageContraptionEntity> nearby = reference.level().getEntitiesOfClass(
                CarriageContraptionEntity.class,
                reference.getBoundingBox().inflate(96.0),
                c -> !c.isRemoved() && isSameTrain(reference, c)
        );
        if (nearby.isEmpty()) {
            result.add(reference);
            return result;
        }
        nearby.sort(Comparator.comparingInt(c -> c.carriageIndex));
        return nearby;
    }

    public static List<TrainMountedCannonEntity> getForCarriage(Level level, int carriageId) {
        List<TrainMountedCannonEntity> result = new ArrayList<>();
        for (TrainMountedCannonEntity cannon : mapFor(level).values()) {
            if (cannon == null || cannon.isRemoved() || cannon.level() != level) {
                continue;
            }
            if (cannon.getParentCarriageId() == carriageId) {
                result.add(cannon);
            }
        }
        return result;
    }

    public static List<TrainMountedCannonEntity> getForTrain(
            Level level,
            CarriageContraptionEntity playerCarriage
    ) {
        List<TrainMountedCannonEntity> result = new ArrayList<>();
        for (TrainMountedCannonEntity cannon : mapFor(level).values()) {
            if (cannon == null || cannon.isRemoved() || cannon.level() != level) {
                continue;
            }
            CarriageContraptionEntity parent = cannon.getParentCarriage();
            if (parent != null && !parent.isRemoved() && isSameTrain(playerCarriage, parent)) {
                result.add(cannon);
            }
        }
        return result;
    }

    public static void flushAndDiscardAllForCarriage(CarriageContraptionEntity carriage) {
        Level level = carriage.level();
        int carriageId = carriage.getId();
        Map<Integer, TrainMountedCannonEntity> map = mapFor(level);

        List<TrainMountedCannonEntity> matching = new ArrayList<>();
        for (TrainMountedCannonEntity cannon : map.values()) {
            if (cannon != null && cannon.getParentCarriageId() == carriageId) {
                matching.add(cannon);
            }
        }

        Contraption contraption = carriage.getContraption();
        for (TrainMountedCannonEntity cannonEntity : matching) {
            map.remove(cannonEntity.getId(), cannonEntity);
            BlockPos localMountPos = cannonEntity.getLocalMountPos();

            if (!level.isClientSide && contraption != null && cannonEntity.getContraption() != null) {
                StructureBlockInfo info = contraption.getBlocks().get(localMountPos);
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
                            localMountPos,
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