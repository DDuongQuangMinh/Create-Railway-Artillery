// ModBlockEntities.java
package com.dduongquangminh.railway_artillery.registry;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMountBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, RailwayArtillery.MOD_ID);

    public static final RegistryObject<BlockEntityType<TrainCannonMountBlockEntity>> TRAIN_CANNON_MOUNT =
            BLOCK_ENTITIES.register("train_cannon_mount",
                    () -> BlockEntityType.Builder.of(
                            TrainCannonMountBlockEntity::new,
                            ModBlocks.TRAIN_CANNON_MOUNT.get()
                    ).build(null));

    public static void register(IEventBus bus) { BLOCK_ENTITIES.register(bus); }
}