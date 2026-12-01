package com.dduongquangminh.railway_artillery.registry;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.content.cannon.TrainMountedCannonEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, RailwayArtillery.MOD_ID);

    public static final RegistryObject<EntityType<TrainMountedCannonEntity>> TRAIN_MOUNTED_CANNON =
            ENTITIES.register("train_mounted_cannon",
                    () -> EntityType.Builder.<TrainMountedCannonEntity>of(
                                    TrainMountedCannonEntity::new, MobCategory.MISC
                            )
                            .sized(1.0f, 1.0f)
                            .clientTrackingRange(16)
                            .updateInterval(1)
                            .fireImmune()
                            .build("train_mounted_cannon"));

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
    }
}