package com.dduongquangminh.railway_artillery.registry;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RailwayArtillery.MOD_ID);

    public static final RegistryObject<CreativeModeTab> MAIN_TAB = CREATIVE_TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.railway_artillery"))
                    .icon(() -> new ItemStack(ModItems.TRAIN_CANNON_MOUNT.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.TRAIN_CANNON_MOUNT.get());
                    })
                    .build()
    );

    public static void register(IEventBus bus) {
        CREATIVE_TABS.register(bus);
    }
}