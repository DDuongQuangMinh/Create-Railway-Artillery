package com.dduongquangminh.railway_artillery.content.cannon;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import com.dduongquangminh.railway_artillery.config.RailwayArtilleryConfig;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

@Mod.EventBusSubscriber(modid = RailwayArtillery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class TrainCannonBallisticsEvents {

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        if (!(event.getEntity() instanceof Projectile projectile)) {
            return;
        }

        TrainMountedCannonEntity firingCannon = TrainMountedCannonEntity.CURRENTLY_FIRING.get();
        if (firingCannon == null) {
            return;
        }

        TrainMountedCannonEntity.PROJECTILES_SPAWNED_THIS_SHOT.set(
                TrainMountedCannonEntity.PROJECTILES_SPAWNED_THIS_SHOT.get() + 1
        );

        CarriageContraptionEntity parent = firingCannon.getParentCarriage();

        if (projectile instanceof AbstractCannonProjectile cannonProjectile) {
            cannonProjectile.addUntouchableEntity(firingCannon, 12);
            if (parent != null && !parent.isRemoved()) {
                cannonProjectile.addUntouchableEntity(parent, 12);
            }
        }

        if (RailwayArtilleryConfig.ENABLE_TRAIN_VELOCITY_INHERITANCE.get()
                && parent != null && !parent.isRemoved()) {
            Vec3 trainVelocity = firingCannon.getDeltaMovement();
            if (trainVelocity.lengthSqr() > 1.0e-7) {
                projectile.setDeltaMovement(projectile.getDeltaMovement().add(trainVelocity));
                projectile.hasImpulse = true;
            }
        }

        RailwayArtillery.LOGGER.debug(
                "[Ballistics] Spawned {} at pos=({}, {}, {}) vel=({}, {}, {})",
                projectile.getClass().getSimpleName(),
                String.format("%.2f", projectile.getX()),
                String.format("%.2f", projectile.getY()),
                String.format("%.2f", projectile.getZ()),
                String.format("%.2f", projectile.getDeltaMovement().x),
                String.format("%.2f", projectile.getDeltaMovement().y),
                String.format("%.2f", projectile.getDeltaMovement().z)
        );
    }
}