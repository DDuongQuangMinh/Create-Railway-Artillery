package com.dduongquangminh.railway_artillery.content.cannon;

import com.dduongquangminh.railway_artillery.registry.ModEntities;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.cannon_control.ControlPitchContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;

public class TrainMountedCannonEntity extends PitchOrientedContraptionEntity {

    private static final EntityDataAccessor<Integer> PARENT_CARRIAGE_ID =
            SynchedEntityData.defineId(TrainMountedCannonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> LOCAL_MOUNT_POS =
            SynchedEntityData.defineId(TrainMountedCannonEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> CANNON_Y_OFFSET =
            SynchedEntityData.defineId(TrainMountedCannonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> TURRET_YAW =
            SynchedEntityData.defineId(TrainMountedCannonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TURRET_PITCH =
            SynchedEntityData.defineId(TrainMountedCannonEntity.class, EntityDataSerializers.FLOAT);

    private final TrainCannonController controller;

    public TrainMountedCannonEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.controller = new TrainCannonController(this);
        this.noPhysics = true;
    }

    public static TrainMountedCannonEntity create(
            Level level,
            AbstractMountedCannonContraption contraption,
            CarriageContraptionEntity parent,
            BlockPos localMountPos,
            int yOffset,
            float turretYaw,
            float turretPitch
    ) {
        TrainMountedCannonEntity entity = new TrainMountedCannonEntity(ModEntities.TRAIN_MOUNTED_CANNON.get(), level);
        entity.setContraption(contraption);
        Direction initialDir = contraption.initialOrientation() != null
                ? contraption.initialOrientation()
                : Direction.NORTH;
        entity.setInitialOrientation(initialDir);
        entity.startAtInitialYaw();
        entity.bindToCarriage(parent.getId(), localMountPos, yOffset, turretYaw, turretPitch);
        entity.syncToParentCarriage(parent);
        return entity;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PARENT_CARRIAGE_ID, -1);
        entityData.define(LOCAL_MOUNT_POS, BlockPos.ZERO);
        entityData.define(CANNON_Y_OFFSET, 1);
        entityData.define(TURRET_YAW, 0f);
        entityData.define(TURRET_PITCH, 0f);
    }

    public void bindToCarriage(int parentId, BlockPos localMountPos, int yOffset, float turretYaw, float turretPitch) {
        entityData.set(PARENT_CARRIAGE_ID, parentId);
        entityData.set(LOCAL_MOUNT_POS, localMountPos);
        entityData.set(CANNON_Y_OFFSET, yOffset);
        entityData.set(TURRET_YAW, turretYaw);
        entityData.set(TURRET_PITCH, turretPitch);
        TrainCannonTracker.register(this);
    }

    public int getParentCarriageId() { return entityData.get(PARENT_CARRIAGE_ID); }
    public BlockPos getLocalMountPos() { return entityData.get(LOCAL_MOUNT_POS); }
    public int getCannonYOffset() { return entityData.get(CANNON_Y_OFFSET); }
    public float getTurretYaw() { return entityData.get(TURRET_YAW); }
    public float getTurretPitch() { return entityData.get(TURRET_PITCH); }

    public void setTurretAngles(float yaw, float pitch) {
        entityData.set(TURRET_YAW, yaw);
        entityData.set(TURRET_PITCH, pitch);
    }

    @Nullable
    public CarriageContraptionEntity getParentCarriage() {
        int id = getParentCarriageId();
        if (id < 0) return null;
        Entity e = level().getEntity(id);
        return e instanceof CarriageContraptionEntity carriage ? carriage : null;
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        TrainCannonTracker.register(this);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PARENT_CARRIAGE_ID.equals(key) || LOCAL_MOUNT_POS.equals(key)) {
            TrainCannonTracker.register(this);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        TrainCannonTracker.unregister(this);
        super.remove(reason);
    }

    @Override
    public ControlPitchContraption getController() {
        return controller;
    }

    @Override
    public void disassemble() {
        // Prevent CBC from ever dumping cannon blocks mid-transit; ContraptionMixin owns disassembly
    }

    @Override
    public boolean shouldBeSaved() {
        // Authoritative state lives in the TrainCannonMount NBT inside the Create Train
        return false;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int lerpSteps, boolean teleport) {
        // Suppress vanilla network position interpolation while locked to a live parent carriage
        if (getParentCarriage() != null) {
            return;
        }
        super.lerpTo(x, y, z, yRot, xRot, lerpSteps, teleport);
    }

    @Override
    protected boolean updateOrientation(boolean rotationLock, boolean wasStalled, Entity ridingEntity, boolean isOnCoupling) {
        // Orientation is driven directly by syncToParentCarriage()
        return false;
    }

    @Override
    public void tick() {
        CarriageContraptionEntity parent = getParentCarriage();
        if (!level().isClientSide && (parent == null || parent.isRemoved())) {
            if (tickCount > 5) {
                discard();
                return;
            }
        }

        // Let Entity/Contraption advance internal state; TrainCannonSyncEvents handles
        // transform syncing AFTER Create's railway manager moves the parent carriage.
        super.tick();
    }

    /**
     * Syncs both t-1 (xo/prevYaw/prevPitch) and t (x/yaw/pitch) directly from the parent
     * CarriageContraptionEntity AFTER Create's railway tick has moved the train.
     */
    public void syncToParentCarriage(CarriageContraptionEntity parent) {
        if (contraption == null || parent.isRemoved()) {
            return;
        }

        // Exact integer block offset from the carriage's pivot (0,0,0) to the cannon's pivot block
        BlockPos localCannonPos = getLocalMountPos().above(getCannonYOffset());
        Vec3 offsetFromCarriagePivot = Vec3.atLowerCornerOf(localCannonPos);

        // Both carriage and cannon share the same +0.5 block-center pivot, so adding rotated
        // integer block offsets to parent.position() keeps the cannon dead-center on the mount
        Vec3 prevWorldPos = parent.getPrevPositionVec()
                .add(parent.applyRotation(offsetFromCarriagePivot, 0.0f));
        Vec3 currWorldPos = parent.position()
                .add(parent.applyRotation(offsetFromCarriagePivot, 1.0f));

        this.xo = this.xOld = prevWorldPos.x;
        this.yo = this.yOld = prevWorldPos.y;
        this.zo = this.zOld = prevWorldPos.z;
        this.setPosRaw(currWorldPos.x, currWorldPos.y, currWorldPos.z);
        this.setDeltaMovement(currWorldPos.subtract(prevWorldPos));
        this.setBoundingBox(this.makeBoundingBox());

        // Measure the carriage's exact yaw change directly from its rendered rotation matrix
        Vec3 refZ = new Vec3(0.0, 0.0, 1.0);
        Vec3 prevRotZ = parent.applyRotation(refZ, 0.0f);
        Vec3 currRotZ = parent.applyRotation(refZ, 1.0f);

        float prevCwDelta = (float) Math.toDegrees(Math.atan2(-prevRotZ.x, prevRotZ.z));
        float currCwDelta = (float) Math.toDegrees(Math.atan2(-currRotZ.x, currRotZ.z));
        float stepDelta = net.minecraft.util.Mth.wrapDegrees(currCwDelta - prevCwDelta);

        float baseYaw = getInitialYaw() + getTurretYaw();
        this.prevYaw = baseYaw + prevCwDelta;
        this.yaw = this.prevYaw + stepDelta;

        // Project the barrel's local forward vector onto world Y for track slopes
        Vec3 localFwd = Vec3.atLowerCornerOf(getInitialOrientation().getNormal());
        Vec3 prevWorldFwd = parent.applyRotation(localFwd, 0.0f);
        Vec3 currWorldFwd = parent.applyRotation(localFwd, 1.0f);

        float prevSlopePitch = (float) Math.toDegrees(
                Math.asin(net.minecraft.util.Mth.clamp(prevWorldFwd.y, -1.0, 1.0))
        );
        float currSlopePitch = (float) Math.toDegrees(
                Math.asin(net.minecraft.util.Mth.clamp(currWorldFwd.y, -1.0, 1.0))
        );

        float turretPitch = getTurretPitch();
        this.prevPitch = prevSlopePitch + turretPitch;
        this.pitch = currSlopePitch + turretPitch;
    }

    @Override
    protected void tickContraption() {
        if (contraption instanceof AbstractMountedCannonContraption cannon) {
            cannon.tick(level(), this);
        }
    }

    /**
     * Locks both previous (t-1) and current (t) world position & rotation directly
     * to the parent CarriageContraptionEntity so client partialTick interpolation is jitter-free.
     */

    @Override
    protected void writeAdditional(CompoundTag compound, boolean spawnPacket) {
        super.writeAdditional(compound, spawnPacket);
        compound.putInt("ParentCarriageId", getParentCarriageId());
        compound.putLong("LocalMountPos", getLocalMountPos().asLong());
        compound.putInt("CannonYOffset", getCannonYOffset());
        compound.putFloat("TurretYaw", getTurretYaw());
        compound.putFloat("TurretPitch", getTurretPitch());
    }

    @Override
    protected void readAdditional(CompoundTag compound, boolean spawnPacket) {
        super.readAdditional(compound, spawnPacket);
        if (compound.contains("ParentCarriageId")) {
            bindToCarriage(
                    compound.getInt("ParentCarriageId"),
                    BlockPos.of(compound.getLong("LocalMountPos")),
                    compound.getInt("CannonYOffset"),
                    compound.getFloat("TurretYaw"),
                    compound.getFloat("TurretPitch")
            );
        }
    }
}