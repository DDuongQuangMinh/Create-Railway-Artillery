package com.dduongquangminh.railway_artillery.content.cannon;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.config.RailwayArtilleryConfig;
import com.dduongquangminh.railway_artillery.registry.ModEntities;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.cannon_control.ControlPitchContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.MountedAutocannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.MountedBigCannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;
import rbasamoyai.createbigcannons.munitions.autocannon.AutocannonAmmoItem;

public class TrainMountedCannonEntity extends PitchOrientedContraptionEntity {

    public static final ThreadLocal<TrainMountedCannonEntity> CURRENTLY_FIRING = new ThreadLocal<>();
    public static final ThreadLocal<Integer> PROJECTILES_SPAWNED_THIS_SHOT = ThreadLocal.withInitial(() -> 0);

    private static final int AUTOCANNON_FIRE_RATE_POWER = 15;
    private static final float BIG_CANNON_RECOIL_BLOCKS = 0.45f;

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
    private static final EntityDataAccessor<Integer> ONBOARD_AMMO_COUNT =
            SynchedEntityData.defineId(TrainMountedCannonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GUNNER_ID =
            SynchedEntityData.defineId(TrainMountedCannonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> BIG_CANNON_STATUS =
            SynchedEntityData.defineId(TrainMountedCannonEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> RELOAD_TICKS_LEFT =
            SynchedEntityData.defineId(TrainMountedCannonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FIRE_EVENT_COUNTER =
            SynchedEntityData.defineId(TrainMountedCannonEntity.class, EntityDataSerializers.INT);

    private final TrainCannonController controller;

    // Server-side aiming, ownership & firing state
    private float targetTurretYaw = 0f;
    private float targetTurretPitch = 0f;
    private boolean hasAimTarget = false;
    private boolean firingRequested = false;
    private boolean wasFiring = false;
    private int gunnerInputTimeout = 0;
    private int gunnerClaimTimeout = 0;
    private int fireCooldown = 0;
    private int dryFireLogCooldown = 0;
    private int ammoScanCooldown = 0;
    private int bigCannonReloadTimer = 0;

    // Tick-stable angles & visual recoil for smooth sub-frame interpolation
    private float prevRenderTurretYaw = 0f;
    private float renderTurretYaw = 0f;
    private float prevRenderTurretPitch = 0f;
    private float renderTurretPitch = 0f;
    private boolean renderAnglesInitialized = false;

    private int lastSeenFireCounter = 0;
    private float prevRecoilOffset = 0f;
    private float recoilOffset = 0f;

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
        entity.targetTurretYaw = turretYaw;
        entity.targetTurretPitch = turretPitch;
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
        entityData.define(ONBOARD_AMMO_COUNT, -1);
        entityData.define(GUNNER_ID, -1);
        entityData.define(BIG_CANNON_STATUS, BigCannonAutoloader.STATUS_MANUAL);
        entityData.define(RELOAD_TICKS_LEFT, 0);
        entityData.define(FIRE_EVENT_COUNTER, 0);
    }

    public void bindToCarriage(int parentId, BlockPos localMountPos, int yOffset, float turretYaw, float turretPitch) {
        entityData.set(PARENT_CARRIAGE_ID, parentId);
        entityData.set(LOCAL_MOUNT_POS, localMountPos);
        entityData.set(CANNON_Y_OFFSET, yOffset);
        entityData.set(TURRET_YAW, turretYaw);
        entityData.set(TURRET_PITCH, turretPitch);
        if (!renderAnglesInitialized) {
            prevRenderTurretYaw = renderTurretYaw = turretYaw;
            prevRenderTurretPitch = renderTurretPitch = turretPitch;
            renderAnglesInitialized = true;
        }
        TrainCannonTracker.register(this);
    }

    public int getParentCarriageId() { return entityData.get(PARENT_CARRIAGE_ID); }
    public BlockPos getLocalMountPos() { return entityData.get(LOCAL_MOUNT_POS); }
    public int getCannonYOffset() { return entityData.get(CANNON_Y_OFFSET); }
    public float getTurretYaw() { return entityData.get(TURRET_YAW); }
    public float getTurretPitch() { return entityData.get(TURRET_PITCH); }
    public int getOnboardAmmoCount() { return entityData.get(ONBOARD_AMMO_COUNT); }
    public int getGunnerId() { return entityData.get(GUNNER_ID); }
    public byte getBigCannonStatus() { return entityData.get(BIG_CANNON_STATUS); }
    public int getReloadTicksLeft() { return entityData.get(RELOAD_TICKS_LEFT); }

    public boolean isAutocannon() {
        return contraption instanceof MountedAutocannonContraption;
    }

    public boolean isBigCannon() {
        return contraption instanceof MountedBigCannonContraption;
    }

    public boolean canBeControlledBy(Player player) {
        int currentGunner = getGunnerId();
        return currentGunner < 0 || currentGunner == player.getId();
    }

    public boolean isControlledBy(Player player) {
        return getGunnerId() == player.getId();
    }

    public void releaseGunner(Player player) {
        if (isControlledBy(player)) {
            entityData.set(GUNNER_ID, -1);
            this.gunnerClaimTimeout = 0;
            this.firingRequested = false;
            this.gunnerInputTimeout = 0;
        }
    }

    public void setTurretAngles(float yaw, float pitch) {
        entityData.set(TURRET_YAW, yaw);
        entityData.set(TURRET_PITCH, pitch);
    }

    @Override
    public float maximumDepression() {
        return isAutocannon()
                ? RailwayArtilleryConfig.AUTOCANNON_MAX_DEPRESSION.get().floatValue()
                : RailwayArtilleryConfig.BIG_CANNON_MAX_DEPRESSION.get().floatValue();
    }

    @Override
    public float maximumElevation() {
        return isAutocannon()
                ? RailwayArtilleryConfig.AUTOCANNON_MAX_ELEVATION.get().floatValue()
                : RailwayArtilleryConfig.BIG_CANNON_MAX_ELEVATION.get().floatValue();
    }

    public void handleGunnerInput(ServerPlayer player, float targetYaw, float targetPitch, boolean firing) {
        if (!canBeControlledBy(player)) {
            return;
        }
        entityData.set(GUNNER_ID, player.getId());
        this.gunnerClaimTimeout = 15;
        this.targetTurretYaw = Mth.wrapDegrees(targetYaw);
        this.targetTurretPitch = clampTurretPitch(targetPitch);
        this.hasAimTarget = true;
        this.firingRequested = firing;
        this.gunnerInputTimeout = firing ? 5 : 0;
    }

    public float clampTurretPitch(float desiredPitch) {
        return Mth.clamp(desiredPitch, -maximumDepression(), maximumElevation());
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
        // Prevent CBC from dumping cannon blocks mid-transit; ContraptionMixin owns disassembly
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int lerpSteps, boolean teleport) {
        if (getParentCarriage() != null) {
            return;
        }
        super.lerpTo(x, y, z, yRot, xRot, lerpSteps, teleport);
    }

    @Override
    protected boolean updateOrientation(boolean rotationLock, boolean wasStalled, Entity ridingEntity, boolean isOnCoupling) {
        return false;
    }

    private void advanceTurretInterpolation() {
        float syncedYaw = getTurretYaw();
        float syncedPitch = getTurretPitch();
        if (!renderAnglesInitialized) {
            prevRenderTurretYaw = renderTurretYaw = syncedYaw;
            prevRenderTurretPitch = renderTurretPitch = syncedPitch;
            renderAnglesInitialized = true;
        } else {
            prevRenderTurretYaw = renderTurretYaw;
            prevRenderTurretPitch = renderTurretPitch;

            if (level().isClientSide) {
                float yawDiff = Mth.wrapDegrees(syncedYaw - renderTurretYaw);
                renderTurretYaw = Mth.wrapDegrees(renderTurretYaw + yawDiff * 0.6f);
                renderTurretPitch = renderTurretPitch + (syncedPitch - renderTurretPitch) * 0.6f;
            } else {
                renderTurretYaw = syncedYaw;
                renderTurretPitch = syncedPitch;
            }
        }

        // Smooth visual recoil kickback and spring return
        prevRecoilOffset = recoilOffset;
        int counter = entityData.get(FIRE_EVENT_COUNTER);
        if (counter != lastSeenFireCounter) {
            lastSeenFireCounter = counter;
            if (isBigCannon() && RailwayArtilleryConfig.ENABLE_BIG_CANNON_RECOIL.get()) {
                recoilOffset = BIG_CANNON_RECOIL_BLOCKS;
            }
        } else if (recoilOffset > 0.001f) {
            recoilOffset *= 0.78f;
            if (recoilOffset < 0.002f) {
                recoilOffset = 0f;
            }
        }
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

        advanceTurretInterpolation();
        super.tick();
    }

    @Override
    protected void tickContraption() {
        if (!level().isClientSide) {
            if (fireCooldown > 0) fireCooldown--;
            if (dryFireLogCooldown > 0) dryFireLogCooldown--;
            if (ammoScanCooldown > 0) ammoScanCooldown--;

            if (gunnerInputTimeout > 0) {
                gunnerInputTimeout--;
                if (gunnerInputTimeout == 0) {
                    firingRequested = false;
                }
            }

            if (gunnerClaimTimeout > 0) {
                gunnerClaimTimeout--;
                int gunnerId = getGunnerId();
                Entity gunner = gunnerId >= 0 ? level().getEntity(gunnerId) : null;
                if (gunnerClaimTimeout == 0 || gunner == null || !gunner.isAlive()) {
                    entityData.set(GUNNER_ID, -1);
                    gunnerClaimTimeout = 0;
                    firingRequested = false;
                }
            }

            if (hasAimTarget) {
                slewTurretTowardTarget();
            }

            if (level() instanceof ServerLevel serverLevel) {
                CarriageContraptionEntity parent = getParentCarriage();
                if (parent != null && !parent.isRemoved()) {
                    if (isAutocannon()) {
                        if (RailwayArtilleryConfig.ENABLE_ONBOARD_AMMO_FEEDING.get()) {
                            feedAmmoFromTrain(parent);
                        }
                    } else if (contraption instanceof MountedBigCannonContraption bigCannon) {
                        tickBigCannonReload(bigCannon, parent);
                    }

                    if (ammoScanCooldown == 0) {
                        ammoScanCooldown = 10;
                        updateSyncedAmmoCount(parent);
                    }
                }

                // Sync CBC autocannon breech fireRate: >0 while trigger held, 0 when released
                if (contraption instanceof MountedAutocannonContraption autocannon) {
                    int desiredRate = firingRequested ? AUTOCANNON_FIRE_RATE_POWER : 0;
                    if (autocannon.getReferencedFireRate() != desiredRate) {
                        autocannon.onRedstoneUpdate(serverLevel, this, firingRequested, desiredRate, controller);
                    }
                }

                if (firingRequested) {
                    if (parent != null && !parent.isRemoved()) {
                        syncToParentCarriage(parent);
                    }
                    tryFireFromTrain(serverLevel);
                }
                wasFiring = firingRequested;
            }
        }

        if (contraption instanceof AbstractMountedCannonContraption cannon) {
            cannon.tick(level(), this);
        }
    }

    private void tickBigCannonReload(MountedBigCannonContraption bigCannon, CarriageContraptionEntity parent) {
        if (BigCannonAutoloader.isChamberLoaded(bigCannon)) {
            BigCannonAutoloader.setQuickfiringBreechOpen(bigCannon, this, false);
            bigCannonReloadTimer = 0;
            entityData.set(RELOAD_TICKS_LEFT, 0);
            entityData.set(BIG_CANNON_STATUS, BigCannonAutoloader.STATUS_READY);
            return;
        }

        if (!RailwayArtilleryConfig.ENABLE_ONBOARD_AMMO_FEEDING.get()) {
            BigCannonAutoloader.setQuickfiringBreechOpen(bigCannon, this, false);
            entityData.set(RELOAD_TICKS_LEFT, 0);
            entityData.set(BIG_CANNON_STATUS, BigCannonAutoloader.STATUS_MANUAL);
            return;
        }

        // Clear spent Big Cartridge casings immediately after firing
        BigCannonAutoloader.ejectSpentCasings(bigCannon, this, parent);

        if (bigCannonReloadTimer > 0) {
            bigCannonReloadTimer--;
            entityData.set(RELOAD_TICKS_LEFT, bigCannonReloadTimer);
            entityData.set(BIG_CANNON_STATUS, BigCannonAutoloader.STATUS_RELOADING);

            // Animate Quick-Firing Breech open during reload, then close shortly before ready
            boolean keepOpen = bigCannonReloadTimer > 8;
            BigCannonAutoloader.setQuickfiringBreechOpen(bigCannon, this, keepOpen);

            if (bigCannonReloadTimer == 0) {
                byte result = BigCannonAutoloader.tryLoadFromTrain(bigCannon, this, parent);
                BigCannonAutoloader.setQuickfiringBreechOpen(bigCannon, this, false);
                entityData.set(BIG_CANNON_STATUS, result);
            }
            return;
        }

        // Chamber is empty and no timer running: check if train has shell + propellant to start reload
        byte supplyStatus = BigCannonAutoloader.checkTrainSupplies(bigCannon, parent);
        if (supplyStatus == BigCannonAutoloader.STATUS_READY) {
            boolean isQf = BigCannonAutoloader.getQuickfiringBreech(bigCannon) != null;
            bigCannonReloadTimer = isQf
                    ? RailwayArtilleryConfig.BIG_CANNON_QF_RELOAD_TICKS.get()
                    : RailwayArtilleryConfig.BIG_CANNON_RELOAD_TICKS.get();
            entityData.set(RELOAD_TICKS_LEFT, bigCannonReloadTimer);
            entityData.set(BIG_CANNON_STATUS, BigCannonAutoloader.STATUS_RELOADING);
            BigCannonAutoloader.setQuickfiringBreechOpen(bigCannon, this, true);
        } else {
            BigCannonAutoloader.setQuickfiringBreechOpen(bigCannon, this, false);
            entityData.set(RELOAD_TICKS_LEFT, 0);
            entityData.set(BIG_CANNON_STATUS, supplyStatus);
        }
    }

    private void slewTurretTowardTarget() {
        boolean autocannon = isAutocannon();
        float maxYawStep = autocannon
                ? RailwayArtilleryConfig.AUTOCANNON_YAW_SPEED.get().floatValue()
                : RailwayArtilleryConfig.BIG_CANNON_YAW_SPEED.get().floatValue();
        float maxPitchStep = autocannon
                ? RailwayArtilleryConfig.AUTOCANNON_PITCH_SPEED.get().floatValue()
                : RailwayArtilleryConfig.BIG_CANNON_PITCH_SPEED.get().floatValue();

        float currentYaw = getTurretYaw();
        float currentPitch = getTurretPitch();

        float yawDiff = Mth.wrapDegrees(targetTurretYaw - currentYaw);
        float nextYaw = Mth.wrapDegrees(
                currentYaw + Mth.clamp(yawDiff, -maxYawStep, maxYawStep)
        );

        float pitchDiff = targetTurretPitch - currentPitch;
        float nextPitch = clampTurretPitch(
                currentPitch + Mth.clamp(pitchDiff, -maxPitchStep, maxPitchStep)
        );

        if (Math.abs(nextYaw - currentYaw) > 0.001f || Math.abs(nextPitch - currentPitch) > 0.001f) {
            setTurretAngles(nextYaw, nextPitch);
            renderTurretYaw = nextYaw;
            renderTurretPitch = nextPitch;
        }
    }

    private void updateSyncedAmmoCount(CarriageContraptionEntity parent) {
        if (isBigCannon()) {
            entityData.set(ONBOARD_AMMO_COUNT, BigCannonAutoloader.countTrainShells(parent));
            return;
        }
        if (!isAutocannon()) {
            entityData.set(ONBOARD_AMMO_COUNT, -1);
            return;
        }

        int total = 0;
        for (CarriageContraptionEntity car : TrainCannonTracker.getTrainCarriages(parent)) {
            if (car.getContraption() == null || car.getContraption().getStorage() == null) {
                continue;
            }
            IItemHandler trainItems = car.getContraption().getStorage().getAllItems();
            if (trainItems == null) {
                continue;
            }
            for (int slot = 0; slot < trainItems.getSlots(); slot++) {
                ItemStack stack = trainItems.getStackInSlot(slot);
                if (!stack.isEmpty() && stack.getItem() instanceof AutocannonAmmoItem) {
                    total += stack.getCount();
                }
            }
        }
        entityData.set(ONBOARD_AMMO_COUNT, total);
    }

    private void feedAmmoFromTrain(CarriageContraptionEntity parent) {
        if (!(contraption instanceof MountedAutocannonContraption autocannon)) {
            return;
        }

        for (CarriageContraptionEntity car : TrainCannonTracker.getTrainCarriages(parent)) {
            if (car.getContraption() == null || car.getContraption().getStorage() == null) {
                continue;
            }
            IItemHandler trainItems = car.getContraption().getStorage().getAllItems();
            if (trainItems == null) {
                continue;
            }

            for (int slot = 0; slot < trainItems.getSlots(); slot++) {
                ItemStack inSlot = trainItems.getStackInSlot(slot);
                if (inSlot.isEmpty()) continue;

                ItemStack oneItem = inSlot.copyWithCount(1);
                ItemStack simRemainder = autocannon.insertItemIntoCannon(oneItem, true);
                if (simRemainder.isEmpty()) {
                    ItemStack extracted = trainItems.extractItem(slot, 1, false);
                    if (!extracted.isEmpty()) {
                        autocannon.insertItemIntoCannon(extracted, false);
                    }
                    return;
                }
            }
        }
    }

    private void tryFireFromTrain(ServerLevel serverLevel) {
        if (!(contraption instanceof AbstractMountedCannonContraption cannon)) {
            return;
        }

        boolean autocannon = cannon instanceof MountedAutocannonContraption;
        if (autocannon) {
            if (fireCooldown > 0) {
                return;
            }
        } else {
            if (wasFiring) {
                return;
            }
            if (cannon instanceof MountedBigCannonContraption bigCannon) {
                if (!BigCannonAutoloader.isQuickfiringBreechClosed(bigCannon)) {
                    return;
                }
            }
        }

        CURRENTLY_FIRING.set(this);
        PROJECTILES_SPAWNED_THIS_SHOT.set(0);
        try {
            cannon.fireShot(serverLevel, this);
            int spawned = PROJECTILES_SPAWNED_THIS_SHOT.get();
            if (spawned > 0) {
                entityData.set(FIRE_EVENT_COUNTER, entityData.get(FIRE_EVENT_COUNTER) + 1);
                if (autocannon) {
                    fireCooldown = RailwayArtilleryConfig.AUTOCANNON_FIRE_INTERVAL_TICKS.get();
                } else {
                    ammoScanCooldown = 0; // Refresh HUD shell count immediately after shot
                }
            } else if (dryFireLogCooldown == 0) {
                dryFireLogCooldown = 20;
                RailwayArtillery.LOGGER.debug(
                        "[FireTest] Dry fire on {} (yaw={}, pitch={})",
                        cannon.getClass().getSimpleName(),
                        String.format("%.1f", this.yaw),
                        String.format("%.1f", this.pitch)
                );
            }
        } finally {
            CURRENTLY_FIRING.remove();
            PROJECTILES_SPAWNED_THIS_SHOT.remove();
        }
    }

    public void syncToParentCarriage(CarriageContraptionEntity parent) {
        if (contraption == null || parent.isRemoved()) {
            return;
        }

        // 1. Update rotation first so barrel recoil uses the exact current aimed axis
        Vec3 refZ = new Vec3(0.0, 0.0, 1.0);
        Vec3 prevRotZ = parent.applyRotation(refZ, 0.0f);
        Vec3 currRotZ = parent.applyRotation(refZ, 1.0f);

        float prevCwDelta = (float) Math.toDegrees(Math.atan2(-prevRotZ.x, prevRotZ.z));
        float currCwDelta = (float) Math.toDegrees(Math.atan2(-currRotZ.x, currRotZ.z));
        float carriageStepDelta = Mth.wrapDegrees(currCwDelta - prevCwDelta);

        float turretYawStep = Mth.wrapDegrees(renderTurretYaw - prevRenderTurretYaw);

        this.prevYaw = getInitialYaw() + prevCwDelta + prevRenderTurretYaw;
        this.yaw = this.prevYaw + carriageStepDelta + turretYawStep;
        this.yRotO = this.prevYaw;
        this.setYRot(this.yaw);

        Direction initialDir = getInitialOrientation();
        if (initialDir == null) {
            initialDir = Direction.NORTH;
        }
        Vec3 localFwd = Vec3.atLowerCornerOf(initialDir.getNormal());
        Vec3 prevWorldFwd = parent.applyRotation(localFwd, 0.0f);
        Vec3 currWorldFwd = parent.applyRotation(localFwd, 1.0f);

        float prevSlopePitch = (float) Math.toDegrees(
                Math.asin(Mth.clamp(prevWorldFwd.y, -1.0, 1.0))
        );
        float currSlopePitch = (float) Math.toDegrees(
                Math.asin(Mth.clamp(currWorldFwd.y, -1.0, 1.0))
        );

        this.prevPitch = prevSlopePitch + prevRenderTurretPitch;
        this.pitch = currSlopePitch + renderTurretPitch;
        this.xRotO = this.prevPitch;
        this.setXRot(this.pitch);

        // 2. Lock base position to mount center and apply damped visual recoil along -barrelAxis
        BlockPos localCannonPos = getLocalMountPos().above(getCannonYOffset());
        Vec3 offsetFromCarriagePivot = Vec3.atLowerCornerOf(localCannonPos);

        Vec3 basePrevPos = parent.getPrevPositionVec()
                .add(parent.applyRotation(offsetFromCarriagePivot, 0.0f));
        Vec3 baseCurrPos = parent.position()
                .add(parent.applyRotation(offsetFromCarriagePivot, 1.0f));

        Vec3 prevWorldPos = basePrevPos;
        Vec3 currWorldPos = baseCurrPos;
        if (prevRecoilOffset > 0.001f || recoilOffset > 0.001f) {
            Vec3 prevBarrelAxis = this.applyRotation(localFwd, 0.0f).normalize();
            Vec3 currBarrelAxis = this.applyRotation(localFwd, 1.0f).normalize();
            prevWorldPos = basePrevPos.subtract(prevBarrelAxis.scale(prevRecoilOffset));
            currWorldPos = baseCurrPos.subtract(currBarrelAxis.scale(recoilOffset));
        }

        this.xo = this.xOld = prevWorldPos.x;
        this.yo = this.yOld = prevWorldPos.y;
        this.zo = this.zOld = prevWorldPos.z;
        this.setPosRaw(currWorldPos.x, currWorldPos.y, currWorldPos.z);
        // Velocity uses pure un-recoiled train motion for accurate projectile velocity inheritance
        this.setDeltaMovement(baseCurrPos.subtract(basePrevPos));
        this.setBoundingBox(this.makeBoundingBox());
    }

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