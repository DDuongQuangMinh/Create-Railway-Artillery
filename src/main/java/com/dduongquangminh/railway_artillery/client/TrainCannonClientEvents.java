package com.dduongquangminh.railway_artillery.client;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.content.cannon.TrainCannonTracker;
import com.dduongquangminh.railway_artillery.content.cannon.TrainMountedCannonEntity;
import com.dduongquangminh.railway_artillery.network.C2SCannonControlPacket;
import com.dduongquangminh.railway_artillery.network.ModNetwork;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

@Mod.EventBusSubscriber(
        modid = RailwayArtillery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = Dist.CLIENT
)
public class TrainCannonClientEvents {

    private static boolean gunnerModeActive = false;
    private static int activeCannonId = -1;
    private static int activeCannonIndex = 0;
    private static int carriageCannonCount = 0;
    private static float lastSentYaw = 0f;
    private static float lastSentPitch = 0f;
    private static boolean holdingServerControl = false;

    public static boolean isGunnerModeActive() { return gunnerModeActive; }
    public static int getActiveCannonIndex() { return activeCannonIndex; }
    public static int getCarriageCannonCount() { return carriageCannonCount; }
    public static float getLastSentYaw() { return lastSentYaw; }
    public static float getLastSentPitch() { return lastSentPitch; }

    @Nullable
    public static TrainMountedCannonEntity getActiveCannon(Minecraft mc) {
        if (!gunnerModeActive || mc.level == null || activeCannonId < 0) {
            return null;
        }
        return mc.level.getEntity(activeCannonId) instanceof TrainMountedCannonEntity cannon && !cannon.isRemoved()
                ? cannon
                : null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            return;
        }

        // 1. Lock every client cannon to its parent carriage right after Create moves trains
        for (TrainMountedCannonEntity cannon : TrainCannonTracker.getClientCannons()) {
            if (cannon.isRemoved() || cannon.level() != mc.level) {
                continue;
            }
            CarriageContraptionEntity parent = cannon.getParentCarriage();
            if (parent != null && !parent.isRemoved()) {
                cannon.syncToParentCarriage(parent);
            }
        }

        // 2. Allow ANY player aboard the train (seated passenger, driver, or standing on deck)
        Player player = mc.player;
        CarriageContraptionEntity playerCarriage = TrainCannonTracker.getBoardedCarriage(player);
        if (player == null || playerCarriage == null) {
            sendReleaseIfNeeded();
            drainToggleAndCycleClicks();
            gunnerModeActive = false;
            carriageCannonCount = 0;
            return;
        }

        List<TrainMountedCannonEntity> cannons = TrainCannonTracker.getForTrain(mc.level, playerCarriage);
        if (cannons.isEmpty()) {
            sendReleaseIfNeeded();
            drainToggleAndCycleClicks();
            gunnerModeActive = false;
            carriageCannonCount = 0;
            return;
        }

        // Deterministic sort: front carriage to rear carriage, then mount position
        cannons.sort(Comparator
                .comparingInt((TrainMountedCannonEntity c) -> {
                    CarriageContraptionEntity p = c.getParentCarriage();
                    return p != null ? p.carriageIndex : Integer.MAX_VALUE;
                })
                .thenComparingLong(c -> c.getLocalMountPos().asLong())
        );
        carriageCannonCount = cannons.size();

        while (ModKeyMappings.TOGGLE_GUNNER_MODE.consumeClick()) {
            if (gunnerModeActive) {
                sendReleaseIfNeeded();
                gunnerModeActive = false;
                player.displayClientMessage(Component.literal("Gunner Mode: OFF"), true);
            } else {
                TrainMountedCannonEntity available = findNearestAvailableCannon(cannons, player);
                if (available == null) {
                    player.displayClientMessage(
                            Component.literal("All cannons on this train are currently manned"),
                            true
                    );
                } else {
                    activeCannonId = available.getId();
                    activeCannonIndex = cannons.indexOf(available);
                    gunnerModeActive = true;
                    player.displayClientMessage(Component.literal("Gunner Mode: ON"), true);
                }
            }
        }

        if (!gunnerModeActive || mc.screen != null) {
            sendReleaseIfNeeded();
            drainCycleClicks();
            return;
        }

        TrainMountedCannonEntity selectedCannon = resolveSelectedAvailableCannon(cannons, player);
        if (selectedCannon == null) {
            sendReleaseIfNeeded();
            gunnerModeActive = false;
            player.displayClientMessage(
                    Component.literal("Cannon taken by another gunner"),
                    true
            );
            return;
        }

        if (cannons.size() > 1) {
            while (ModKeyMappings.CYCLE_CANNON.consumeClick()) {
                TrainMountedCannonEntity next = findNextAvailableCannon(cannons, activeCannonIndex, player);
                if (next != null && next.getId() != selectedCannon.getId()) {
                    sendReleaseIfNeeded();
                    selectedCannon = next;
                    activeCannonId = next.getId();
                    activeCannonIndex = cannons.indexOf(next);
                } else {
                    player.displayClientMessage(
                            Component.literal("No other unmanned cannons available"),
                            true
                    );
                }
            }
        } else {
            drainCycleClicks();
        }

        CarriageContraptionEntity cannonCarriage = selectedCannon.getParentCarriage();
        if (cannonCarriage == null || cannonCarriage.isRemoved()) {
            sendReleaseIfNeeded();
            return;
        }

        // Transform player's look vector into the selected cannon's own carriage space
        Vec3 worldLook = player.getLookAngle();
        Vec3 localLook = cannonCarriage.reverseRotation(worldLook, 1.0f);

        Direction initDir = selectedCannon.getInitialOrientation();
        Vec3 initFwd = Vec3.atLowerCornerOf(initDir.getNormal());
        Vec3 initRight = new Vec3(-initFwd.z, 0.0, initFwd.x);

        double fwdDot = localLook.x * initFwd.x + localLook.z * initFwd.z;
        double rightDot = localLook.x * initRight.x + localLook.z * initRight.z;
        float desiredTurretYaw = (float) Math.toDegrees(Math.atan2(rightDot, fwdDot));

        double horiz = Math.hypot(localLook.x, localLook.z);
        float desiredTurretPitch = (float) Math.toDegrees(Math.atan2(localLook.y, horiz));

        boolean firing = mc.options.keyAttack.isDown() || ModKeyMappings.FIRE_CANNON.isDown();

        activeCannonId = selectedCannon.getId();
        lastSentYaw = desiredTurretYaw;
        lastSentPitch = selectedCannon.clampTurretPitch(desiredTurretPitch);
        holdingServerControl = true;

        ModNetwork.CHANNEL.sendToServer(
                new C2SCannonControlPacket(
                        activeCannonId,
                        desiredTurretYaw,
                        desiredTurretPitch,
                        firing,
                        false
                )
        );
    }

    private static void drainCycleClicks() {
        while (ModKeyMappings.CYCLE_CANNON.consumeClick()) {}
    }

    private static void drainToggleAndCycleClicks() {
        while (ModKeyMappings.TOGGLE_GUNNER_MODE.consumeClick()) {}
        drainCycleClicks();
    }

    @Nullable
    private static TrainMountedCannonEntity resolveSelectedAvailableCannon(
            List<TrainMountedCannonEntity> cannons,
            Player player
    ) {
        for (int i = 0; i < cannons.size(); i++) {
            TrainMountedCannonEntity c = cannons.get(i);
            if (c.getId() == activeCannonId && c.canBeControlledBy(player)) {
                activeCannonIndex = i;
                return c;
            }
        }
        TrainMountedCannonEntity fallback = findNearestAvailableCannon(cannons, player);
        if (fallback != null) {
            activeCannonId = fallback.getId();
            activeCannonIndex = cannons.indexOf(fallback);
        }
        return fallback;
    }

    @Nullable
    private static TrainMountedCannonEntity findNearestAvailableCannon(
            List<TrainMountedCannonEntity> cannons,
            Player player
    ) {
        TrainMountedCannonEntity closest = null;
        double bestDistSq = Double.MAX_VALUE;
        for (TrainMountedCannonEntity cannon : cannons) {
            if (!cannon.canBeControlledBy(player)) continue;
            double distSq = cannon.distanceToSqr(player);
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                closest = cannon;
            }
        }
        return closest;
    }

    @Nullable
    private static TrainMountedCannonEntity findNextAvailableCannon(
            List<TrainMountedCannonEntity> cannons,
            int currentIndex,
            Player player
    ) {
        int size = cannons.size();
        for (int step = 1; step < size; step++) {
            int idx = (currentIndex + step) % size;
            TrainMountedCannonEntity candidate = cannons.get(idx);
            if (candidate.canBeControlledBy(player)) {
                return candidate;
            }
        }
        return null;
    }

    private static void sendReleaseIfNeeded() {
        if (holdingServerControl && activeCannonId >= 0) {
            ModNetwork.CHANNEL.sendToServer(
                    new C2SCannonControlPacket(activeCannonId, lastSentYaw, lastSentPitch, false, true)
            );
        }
        holdingServerControl = false;
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (gunnerModeActive && event.isAttack()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }
}