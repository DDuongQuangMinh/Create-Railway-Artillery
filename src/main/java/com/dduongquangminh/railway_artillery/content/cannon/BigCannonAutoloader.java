package com.dduongquangminh.railway_artillery.content.cannon;

import com.dduongquangminh.railway_artillery.config.RailwayArtilleryConfig;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.cannon_control.contraption.MountedBigCannonContraption;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBehavior;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.quickfiring_breech.QuickfiringBreechBlockEntity;
import rbasamoyai.createbigcannons.munitions.big_cannon.BigCannonMunitionBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.ProjectileBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.BigCannonPropellantBlock;

import java.util.ArrayList;
import java.util.List;

public final class BigCannonAutoloader {

    public static final byte STATUS_READY = 0;
    public static final byte STATUS_RELOADING = 1;
    public static final byte STATUS_NO_SHELL = 2;
    public static final byte STATUS_NO_CHARGE = 3;
    public static final byte STATUS_MANUAL = 4;

    private record ItemSlotRef(IItemHandler handler, int slot, ItemStack stack) {}

    private BigCannonAutoloader() {}

    @Nullable
    public static QuickfiringBreechBlockEntity getQuickfiringBreech(MountedBigCannonContraption cannon) {
        BlockPos startPos = cannon.getStartPos();
        Direction dir = cannon.initialOrientation();
        if (startPos == null || dir == null) {
            return null;
        }
        BlockPos breechPos = startPos.relative(dir.getOpposite());
        BlockEntity be = cannon.presentBlockEntities.get(breechPos);
        return be instanceof QuickfiringBreechBlockEntity qfb ? qfb : null;
    }

    public static void setQuickfiringBreechOpen(
            MountedBigCannonContraption cannon,
            TrainMountedCannonEntity entity,
            boolean shouldBeOpen
    ) {
        QuickfiringBreechBlockEntity qfb = getQuickfiringBreech(cannon);
        if (qfb == null) return;

        boolean currentlyOpen = qfb.isOpen();
        if (currentlyOpen != shouldBeOpen) {
            qfb.toggleOpening();
            BlockPos breechPos = cannon.getStartPos().relative(cannon.initialOrientation().getOpposite());
            syncBlockEntity(cannon, entity, breechPos, qfb);
        }
    }

    public static boolean isQuickfiringBreechClosed(MountedBigCannonContraption cannon) {
        QuickfiringBreechBlockEntity qfb = getQuickfiringBreech(cannon);
        return qfb == null || qfb.getOpenProgress() <= 0;
    }

    public static List<BlockPos> collectBarrelPositions(MountedBigCannonContraption cannon) {
        List<BlockPos> positions = new ArrayList<>();
        BlockPos startPos = cannon.getStartPos();
        Direction dir = cannon.initialOrientation();
        if (startPos == null || dir == null) {
            return positions;
        }

        BlockPos cursor = startPos.immutable();
        for (int i = 0; i < 64; i++) {
            BlockEntity be = cannon.presentBlockEntities.get(cursor);
            if (!(be instanceof IBigCannonBlockEntity)) {
                break;
            }
            positions.add(cursor);
            cursor = cursor.relative(dir);
        }
        return positions;
    }

    /**
     * Returns true if the chamber currently holds at least one ignitable propellant
     * followed by a projectile shell (ready to fire immediately).
     */
    public static boolean isChamberLoaded(MountedBigCannonContraption cannon) {
        Direction dir = cannon.initialOrientation();
        if (dir == null) return false;

        boolean hasPropellant = false;
        for (BlockPos pos : collectBarrelPositions(cannon)) {
            BigCannonBehavior behavior = getBehavior(cannon, pos);
            if (behavior == null) break;

            StructureBlockInfo info = behavior.block();
            if (info == null || info.state().isAir()) {
                return false;
            }

            Block block = info.state().getBlock();
            if (block instanceof BigCannonPropellantBlock prop) {
                if (prop.getChargePower(info) > 0f && prop.canBeIgnited(info, dir)) {
                    hasPropellant = true;
                    continue;
                }
                // Spent casing (e.g., empty Big Cartridge)
                return false;
            }

            if (block instanceof ProjectileBlock<?>) {
                return hasPropellant;
            }

            return false;
        }
        return false;
    }

    /**
     * Clears spent propellant casings (such as empty Big Cartridges) out of the chamber
     * and returns them to train storage (or drops them if all train chests are full).
     */
    public static void ejectSpentCasings(
            MountedBigCannonContraption cannon,
            TrainMountedCannonEntity entity,
            CarriageContraptionEntity parent
    ) {
        Direction dir = cannon.initialOrientation();
        if (dir == null) return;

        for (BlockPos pos : collectBarrelPositions(cannon)) {
            BlockEntity be = cannon.presentBlockEntities.get(pos);
            BigCannonBehavior behavior = getBehavior(cannon, pos);
            if (behavior == null) break;

            StructureBlockInfo info = behavior.block();
            if (info == null || info.state().isAir()) {
                continue;
            }

            Block block = info.state().getBlock();
            if (block instanceof BigCannonPropellantBlock prop
                    && (prop.getChargePower(info) <= 0f || !prop.canBeIgnited(info, dir))) {
                ItemStack extracted = prop.getExtractedItem(info);
                behavior.removeBlock();
                syncBlockEntity(cannon, entity, pos, be);

                if (!extracted.isEmpty()) {
                    insertBackIntoTrainOrDrop(parent, entity, extracted);
                }
            }
        }
    }

    public static int countTrainShells(CarriageContraptionEntity parent) {
        int total = 0;
        for (CarriageContraptionEntity car : TrainCannonTracker.getTrainCarriages(parent)) {
            IItemHandler handler = getStorage(car);
            if (handler == null) continue;
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (isShellStack(stack)) {
                    total += stack.getCount();
                }
            }
        }
        return total;
    }

    /**
     * Checks if train storage has at least one shell and one valid propellant,
     * returning STATUS_READY if loadable, or STATUS_NO_SHELL / STATUS_NO_CHARGE otherwise.
     */
    public static byte checkTrainSupplies(
            MountedBigCannonContraption cannon,
            CarriageContraptionEntity parent
    ) {
        Direction dir = cannon.initialOrientation();
        if (dir == null) return STATUS_NO_SHELL;

        if (findFirstMatching(parent, BigCannonAutoloader::isShellStack) == null) {
            return STATUS_NO_SHELL;
        }
        if (findFirstMatching(parent, s -> isValidPropellantStack(s, dir)) == null) {
            return STATUS_NO_CHARGE;
        }
        return STATUS_READY;
    }

    /**
     * Atomically extracts propellant(s) + a shell from coupled train storage and loads them
     * into the Big Cannon chamber. Returns STATUS_READY on success or an error status.
     */
    public static byte tryLoadFromTrain(
            MountedBigCannonContraption cannon,
            TrainMountedCannonEntity entity,
            CarriageContraptionEntity parent
    ) {
        Direction dir = cannon.initialOrientation();
        if (dir == null) return STATUS_MANUAL;

        List<BlockPos> barrelPositions = collectBarrelPositions(cannon);
        if (barrelPositions.size() < 2) {
            return STATUS_MANUAL;
        }

        // First clear any spent casings left from the previous shot
        ejectSpentCasings(cannon, entity, parent);

        // Do not overwrite if already loaded (e.g., manually rammed before assembly)
        if (isChamberLoaded(cannon)) {
            return STATUS_READY;
        }

        // Only autoload into an empty chamber so we never jam partially hand-loaded barrels
        BigCannonBehavior firstBehavior = getBehavior(cannon, barrelPositions.get(0));
        if (firstBehavior == null || !firstBehavior.block().state().isAir()) {
            return STATUS_MANUAL;
        }

        ItemSlotRef shellRef = findFirstMatching(parent, BigCannonAutoloader::isShellStack);
        if (shellRef == null) {
            return STATUS_NO_SHELL;
        }

        ItemSlotRef firstPropRef = findFirstMatching(parent, s -> isValidPropellantStack(s, dir));
        if (firstPropRef == null) {
            return STATUS_NO_CHARGE;
        }

        int maxSafeCharges = Math.max(1, cannon.getMaxSafeCharges());
        int targetCharges = Math.min(maxSafeCharges, RailwayArtilleryConfig.BIG_CANNON_CHARGES_PER_SHOT.get());
        int maxPropSlots = Math.min(barrelPositions.size() - 1, targetCharges);

        // Load propellant blocks starting from startPos
        int loadedPropBlocks = 0;
        float accumulatedPower = 0f;
        float accumulatedStress = 0f;

        for (int i = 0; i < maxPropSlots && accumulatedPower < targetCharges; i++) {
            BlockPos slotPos = barrelPositions.get(i);
            BigCannonBehavior behavior = getBehavior(cannon, slotPos);
            if (behavior == null || !behavior.block().state().isAir()) {
                break;
            }

            ItemSlotRef propRef = (i == 0)
                    ? firstPropRef
                    : findFirstMatching(parent, s -> isValidPropellantStack(s, dir));
            if (propRef == null) {
                break;
            }

            BlockItem propItem = (BlockItem) propRef.stack().getItem();
            BigCannonPropellantBlock propBlock = (BigCannonPropellantBlock) propItem.getBlock();
            float stress = propBlock.getStressOnCannon(propRef.stack());
            float power = propBlock.getChargePower(propRef.stack());

            // Never exceed the cannon's safe stress limit after the first charge
            if (loadedPropBlocks > 0 && accumulatedStress + stress > maxSafeCharges) {
                break;
            }

            ItemStack preview = propRef.stack().copyWithCount(1);
            StructureBlockInfo handInfo = propBlock.getHandloadingInfo(preview, BlockPos.ZERO, dir);
            if (loadedPropBlocks > 0 && !propBlock.isValidAddition(handInfo, loadedPropBlocks, dir)) {
                break;
            }
            if (!behavior.canLoadBlock(handInfo)) {
                break;
            }

            ItemStack extracted = propRef.handler().extractItem(propRef.slot(), 1, false);
            if (extracted.isEmpty()) {
                break;
            }

            StructureBlockInfo realInfo = propBlock.getHandloadingInfo(extracted, BlockPos.ZERO, dir);
            if (!behavior.tryLoadingBlock(realInfo)) {
                insertBackIntoTrainOrDrop(parent, entity, extracted);
                break;
            }

            syncBlockEntity(cannon, entity, slotPos, cannon.presentBlockEntities.get(slotPos));
            loadedPropBlocks++;
            accumulatedPower += power;
            accumulatedStress += stress;
        }

        if (loadedPropBlocks == 0) {
            return STATUS_NO_CHARGE;
        }

        // Load the projectile immediately in front of the propellant
        BlockPos shellPos = barrelPositions.get(loadedPropBlocks);
        BigCannonBehavior shellBehavior = getBehavior(cannon, shellPos);
        if (shellBehavior == null || !shellBehavior.block().state().isAir()) {
            return STATUS_MANUAL;
        }

        ItemSlotRef freshShellRef = findFirstMatching(parent, BigCannonAutoloader::isShellStack);
        if (freshShellRef == null) {
            return STATUS_NO_SHELL;
        }

        ItemStack extractedShell = freshShellRef.handler().extractItem(freshShellRef.slot(), 1, false);
        if (extractedShell.isEmpty()) {
            return STATUS_NO_SHELL;
        }

        ProjectileBlock<?> projBlock = (ProjectileBlock<?>) ((BlockItem) extractedShell.getItem()).getBlock();
        StructureBlockInfo shellInfo = projBlock.getHandloadingInfo(extractedShell, BlockPos.ZERO, dir);
        if (!shellBehavior.tryLoadingBlock(shellInfo)) {
            insertBackIntoTrainOrDrop(parent, entity, extractedShell);
            return STATUS_MANUAL;
        }

        syncBlockEntity(cannon, entity, shellPos, cannon.presentBlockEntities.get(shellPos));
        cannon.hasFired = false;

        entity.level().playSound(
                null,
                entity.getX(),
                entity.getY(),
                entity.getZ(),
                SoundEvents.IRON_TRAPDOOR_CLOSE,
                SoundSource.BLOCKS,
                0.9f,
                0.75f
        );

        return STATUS_READY;
    }

    @Nullable
    private static BigCannonBehavior getBehavior(MountedBigCannonContraption cannon, BlockPos pos) {
        BlockEntity be = cannon.presentBlockEntities.get(pos);
        if (be instanceof IBigCannonBlockEntity ibce) {
            return ibce.cannonBehavior();
        }
        return null;
    }

    private static void syncBlockEntity(
            MountedBigCannonContraption cannon,
            TrainMountedCannonEntity entity,
            BlockPos pos,
            @Nullable BlockEntity be
    ) {
        if (be == null) return;
        StructureBlockInfo info = cannon.getBlocks().get(pos);
        if (info != null) {
            BigCannonBlock.writeAndSyncSingleBlockData(be, info, entity, cannon);
        }
    }

    @Nullable
    private static IItemHandler getStorage(CarriageContraptionEntity car) {
        if (car.getContraption() == null || car.getContraption().getStorage() == null) {
            return null;
        }
        return car.getContraption().getStorage().getAllItems();
    }

    private static boolean isShellStack(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
            return false;
        }
        return blockItem.getBlock() instanceof ProjectileBlock<?>;
    }

    private static boolean isValidPropellantStack(ItemStack stack, Direction dir) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
            return false;
        }
        if (!(blockItem.getBlock() instanceof BigCannonPropellantBlock prop)) {
            return false;
        }
        if (prop.getChargePower(stack) <= 0f) {
            return false;
        }
        StructureBlockInfo info = prop.getHandloadingInfo(stack.copyWithCount(1), BlockPos.ZERO, dir);
        return prop.canBeIgnited(info, dir);
    }

    @Nullable
    private static ItemSlotRef findFirstMatching(
            CarriageContraptionEntity parent,
            java.util.function.Predicate<ItemStack> predicate
    ) {
        for (CarriageContraptionEntity car : TrainCannonTracker.getTrainCarriages(parent)) {
            IItemHandler handler = getStorage(car);
            if (handler == null) continue;
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (predicate.test(stack)) {
                    return new ItemSlotRef(handler, slot, stack);
                }
            }
        }
        return null;
    }

    private static void insertBackIntoTrainOrDrop(
            CarriageContraptionEntity parent,
            TrainMountedCannonEntity entity,
            ItemStack stack
    ) {
        ItemStack remainder = stack.copy();
        for (CarriageContraptionEntity car : TrainCannonTracker.getTrainCarriages(parent)) {
            IItemHandler handler = getStorage(car);
            if (handler == null) continue;
            remainder = ItemHandlerHelper.insertItemStacked(handler, remainder, false);
            if (remainder.isEmpty()) {
                return;
            }
        }
        if (!remainder.isEmpty()) {
            Containers.dropItemStack(entity.level(), entity.getX(), entity.getY(), entity.getZ(), remainder);
        }
    }
}