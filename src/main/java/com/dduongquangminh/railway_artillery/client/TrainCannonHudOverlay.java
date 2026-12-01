package com.dduongquangminh.railway_artillery.client;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.content.cannon.BigCannonAutoloader;
import com.dduongquangminh.railway_artillery.content.cannon.TrainMountedCannonEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(
        modid = RailwayArtillery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public class TrainCannonHudOverlay {

    public static final IGuiOverlay HUD = (gui, guiGraphics, partialTick, screenWidth, screenHeight) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || !TrainCannonClientEvents.isGunnerModeActive()) {
            return;
        }

        TrainMountedCannonEntity cannon = TrainCannonClientEvents.getActiveCannon(mc);
        if (cannon == null) {
            return;
        }

        Font font = mc.font;
        int panelWidth = 192;
        int panelHeight = 46;
        int x = (screenWidth - panelWidth) / 2;
        int y = screenHeight - 92;

        // Translucent dark backing with brass accent border
        guiGraphics.fill(x, y, x + panelWidth, y + panelHeight, 0xB0141418);
        guiGraphics.fill(x, y, x + panelWidth, y + 1, 0xFFD4A34A);
        guiGraphics.fill(x, y + panelHeight - 1, x + panelWidth, y + panelHeight, 0xFF6B5326);
        guiGraphics.fill(x, y, x + 1, y + panelHeight, 0xFF6B5326);
        guiGraphics.fill(x + panelWidth - 1, y, x + panelWidth, y + panelHeight, 0xFF6B5326);

        // Row 1: Cannon type + turret slot + alignment state
        String typeLabel = cannon.isAutocannon() ? "AUTOCANNON" : "BIG CANNON";
        int count = TrainCannonClientEvents.getCarriageCannonCount();
        if (count > 1) {
            typeLabel += " [" + (TrainCannonClientEvents.getActiveCannonIndex() + 1) + "/" + count + "]";
        }

        float yawErr = Math.abs(Mth.wrapDegrees(TrainCannonClientEvents.getLastSentYaw() - cannon.getTurretYaw()));
        float pitchErr = Math.abs(TrainCannonClientEvents.getLastSentPitch() - cannon.getTurretPitch());
        boolean onTarget = yawErr < 1.5f && pitchErr < 1.5f;

        String statusLabel = onTarget ? "LOCKED" : "SLEWING";
        int statusColor = onTarget ? 0xFF55FF55 : 0xFFFFAA00;

        guiGraphics.drawString(font, typeLabel, x + 6, y + 5, 0xFFFFD97D, true);
        guiGraphics.drawString(
                font,
                statusLabel,
                x + panelWidth - font.width(statusLabel) - 6,
                y + 5,
                statusColor,
                true
        );

        // Row 2: Azimuth & Elevation readouts
        float worldAzimuth = ((cannon.yaw % 360.0f) + 360.0f) % 360.0f;
        float pitch = cannon.pitch;
        String anglesText = String.format("AZM %05.1f\u00B0  |  ELV %+05.1f\u00B0", worldAzimuth, pitch);
        guiGraphics.drawString(font, anglesText, x + 6, y + 18, 0xFFEAEAEA, true);

        // Row 3: Live ammo / Big Cannon reload status + controls hint
        int ammo = cannon.getOnboardAmmoCount();
        String ammoText;
        int ammoColor;

        if (cannon.isBigCannon()) {
            byte state = cannon.getBigCannonStatus();
            if (state == BigCannonAutoloader.STATUS_READY) {
                ammoText = "READY (" + Math.max(0, ammo) + ")";
                ammoColor = 0xFF55FF55;
            } else if (state == BigCannonAutoloader.STATUS_RELOADING) {
                float secs = cannon.getReloadTicksLeft() / 20.0f;
                ammoText = String.format("RELOAD %.1fs", secs);
                ammoColor = 0xFFFFAA00;
            } else if (state == BigCannonAutoloader.STATUS_NO_SHELL) {
                ammoText = "NO SHELL";
                ammoColor = 0xFFFF5555;
            } else if (state == BigCannonAutoloader.STATUS_NO_CHARGE) {
                ammoText = "NO CHARGE";
                ammoColor = 0xFFFF5555;
            } else {
                ammoText = "MANUAL LOAD";
                ammoColor = 0xFFCCCCCC;
            }
        } else if (ammo < 0) {
            ammoText = "BREECH LOAD";
            ammoColor = 0xFFCCCCCC;
        } else if (ammo == 0) {
            ammoText = "AMMO: EMPTY";
            ammoColor = 0xFFFF5555;
        } else {
            ammoText = "AMMO: " + ammo;
            ammoColor = ammo <= 16 ? 0xFFFFAA00 : 0xFF77FF77;
        }

        String controlsHint = count > 1 ? "[V] Next [G] Exit" : "[LMB/F] Fire [G] Exit";
        guiGraphics.drawString(font, ammoText, x + 6, y + 32, ammoColor, true);
        guiGraphics.drawString(
                font,
                controlsHint,
                x + panelWidth - font.width(controlsHint) - 6,
                y + 32,
                0xFF9E9E9E,
                false
        );
    };

    @SubscribeEvent
    public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("train_cannon_hud", HUD);
    }
}