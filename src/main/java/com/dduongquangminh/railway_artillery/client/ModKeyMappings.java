package com.dduongquangminh.railway_artillery.client;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(
        modid = RailwayArtillery.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public class ModKeyMappings {
    public static final String CATEGORY = "key.categories.railway_artillery";

    public static final KeyMapping TOGGLE_GUNNER_MODE = new KeyMapping(
            "key.railway_artillery.toggle_gunner_mode",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            CATEGORY
    );

    public static final KeyMapping FIRE_CANNON = new KeyMapping(
            "key.railway_artillery.fire_cannon",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F,
            CATEGORY
    );

    public static final KeyMapping CYCLE_CANNON = new KeyMapping(
            "key.railway_artillery.cycle_cannon",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            CATEGORY
    );

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_GUNNER_MODE);
        event.register(FIRE_CANNON);
        event.register(CYCLE_CANNON);
    }
}