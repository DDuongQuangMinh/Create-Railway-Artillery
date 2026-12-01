// ModItems.java
package com.dduongquangminh.railway_artillery.registry;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, RailwayArtillery.MOD_ID);

    public static final RegistryObject<Item> TRAIN_CANNON_MOUNT = ITEMS.register(
            "train_cannon_mount",
            () -> new BlockItem(ModBlocks.TRAIN_CANNON_MOUNT.get(), new Item.Properties())
    );

    public static void register(IEventBus bus) { ITEMS.register(bus); }
}