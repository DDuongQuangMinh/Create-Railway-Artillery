package com.dduongquangminh.railway_artillery.content.mount;

import com.dduongquangminh.railway_artillery.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class TrainCannonMountBlockEntity extends BlockEntity {
    public static final String TAG_CANNON_DATA = "CapturedCannon";
    public static final String TAG_CANNON_Y_OFFSET = "CannonYOffset";
    public static final String TAG_TURRET_YAW = "TurretYaw";
    public static final String TAG_TURRET_PITCH = "TurretPitch";

    private CompoundTag capturedCannonData = new CompoundTag();
    private int cannonYOffset = 1;
    private float turretYaw = 0f;
    private float turretPitch = 0f;

    public TrainCannonMountBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRAIN_CANNON_MOUNT.get(), pos, state);
    }

    public CompoundTag getCapturedCannonData() { return capturedCannonData; }
    public int getCannonYOffset() { return cannonYOffset; }

    public void setCapturedCannonData(CompoundTag tag, int yOffset) {
        this.capturedCannonData = tag;
        this.cannonYOffset = yOffset;
        setChanged();
    }

    public void clearCapturedCannon() {
        this.capturedCannonData = new CompoundTag();
        this.cannonYOffset = 1;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!capturedCannonData.isEmpty()) {
            tag.put(TAG_CANNON_DATA, capturedCannonData);
            tag.putInt(TAG_CANNON_Y_OFFSET, cannonYOffset);
        }
        tag.putFloat(TAG_TURRET_YAW, turretYaw);
        tag.putFloat(TAG_TURRET_PITCH, turretPitch);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        capturedCannonData = tag.contains(TAG_CANNON_DATA) ? tag.getCompound(TAG_CANNON_DATA) : new CompoundTag();
        cannonYOffset = tag.contains(TAG_CANNON_Y_OFFSET) ? tag.getInt(TAG_CANNON_Y_OFFSET) : 1;
        turretYaw = tag.getFloat(TAG_TURRET_YAW);
        turretPitch = tag.getFloat(TAG_TURRET_PITCH);
    }
}