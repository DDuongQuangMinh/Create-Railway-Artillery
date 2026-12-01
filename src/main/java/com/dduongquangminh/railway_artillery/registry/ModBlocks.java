// ModBlocks.java
package com.dduongquangminh.railway_artillery.registry;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.content.mount.TrainCannonMountBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, RailwayArtillery.MOD_ID);

    public static final RegistryObject<Block> TRAIN_CANNON_MOUNT = BLOCKS.register(
            "train_cannon_mount",
            () -> new TrainCannonMountBlock(BlockBehaviour.Properties.of()
                    .strength(5.0f, 12.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops())
    );

    public static void register(IEventBus bus) { BLOCKS.register(bus); }
}