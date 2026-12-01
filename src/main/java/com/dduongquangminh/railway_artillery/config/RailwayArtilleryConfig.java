package com.dduongquangminh.railway_artillery.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class RailwayArtilleryConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.DoubleValue AUTOCANNON_MAX_ELEVATION;
    public static final ForgeConfigSpec.DoubleValue AUTOCANNON_MAX_DEPRESSION;
    public static final ForgeConfigSpec.DoubleValue AUTOCANNON_YAW_SPEED;
    public static final ForgeConfigSpec.DoubleValue AUTOCANNON_PITCH_SPEED;
    public static final ForgeConfigSpec.IntValue AUTOCANNON_FIRE_INTERVAL_TICKS;

    public static final ForgeConfigSpec.DoubleValue BIG_CANNON_MAX_ELEVATION;
    public static final ForgeConfigSpec.DoubleValue BIG_CANNON_MAX_DEPRESSION;
    public static final ForgeConfigSpec.DoubleValue BIG_CANNON_YAW_SPEED;
    public static final ForgeConfigSpec.DoubleValue BIG_CANNON_PITCH_SPEED;
    public static final ForgeConfigSpec.IntValue BIG_CANNON_RELOAD_TICKS;
    public static final ForgeConfigSpec.IntValue BIG_CANNON_QF_RELOAD_TICKS;
    public static final ForgeConfigSpec.IntValue BIG_CANNON_CHARGES_PER_SHOT;

    public static final ForgeConfigSpec.BooleanValue ENABLE_ONBOARD_AMMO_FEEDING;
    public static final ForgeConfigSpec.BooleanValue ENABLE_TRAIN_VELOCITY_INHERITANCE;
    public static final ForgeConfigSpec.BooleanValue ENABLE_BIG_CANNON_RECOIL;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("autocannon");
        AUTOCANNON_MAX_ELEVATION = builder
                .comment("Maximum upward elevation angle (degrees) for train-mounted autocannons.")
                .defineInRange("maxElevation", 60.0, 0.0, 89.0);
        AUTOCANNON_MAX_DEPRESSION = builder
                .comment("Maximum downward depression angle (degrees) for train-mounted autocannons.")
                .defineInRange("maxDepression", 30.0, 0.0, 89.0);
        AUTOCANNON_YAW_SPEED = builder
                .comment("Horizontal traverse speed (degrees per tick) for autocannons.")
                .defineInRange("yawSpeed", 8.0, 0.5, 45.0);
        AUTOCANNON_PITCH_SPEED = builder
                .comment("Vertical pitch speed (degrees per tick) for autocannons.")
                .defineInRange("pitchSpeed", 6.0, 0.5, 45.0);
        AUTOCANNON_FIRE_INTERVAL_TICKS = builder
                .comment("Minimum ticks between autocannon shots (3 ticks = ~400 RPM, 4 ticks = 300 RPM).")
                .defineInRange("fireIntervalTicks", 3, 1, 40);
        builder.pop();

        builder.push("big_cannon");
        BIG_CANNON_MAX_ELEVATION = builder
                .comment("Maximum upward elevation angle (degrees) for train-mounted big cannons.")
                .defineInRange("maxElevation", 45.0, 0.0, 89.0);
        BIG_CANNON_MAX_DEPRESSION = builder
                .comment("Maximum downward depression angle (degrees) for train-mounted big cannons.")
                .defineInRange("maxDepression", 15.0, 0.0, 89.0);
        BIG_CANNON_YAW_SPEED = builder
                .comment("Horizontal traverse speed (degrees per tick) for big cannons.")
                .defineInRange("yawSpeed", 2.5, 0.1, 30.0);
        BIG_CANNON_PITCH_SPEED = builder
                .comment("Vertical pitch speed (degrees per tick) for big cannons.")
                .defineInRange("pitchSpeed", 2.0, 0.1, 30.0);
        BIG_CANNON_RELOAD_TICKS = builder
                .comment("Autoload time in ticks for standard-breech big cannons (60 ticks = 3.0 seconds).")
                .defineInRange("reloadTicks", 60, 5, 400);
        BIG_CANNON_QF_RELOAD_TICKS = builder
                .comment("Autoload time in ticks for Quick-Firing Breech big cannons (30 ticks = 1.5 seconds).")
                .defineInRange("quickfiringReloadTicks", 30, 5, 400);
        BIG_CANNON_CHARGES_PER_SHOT = builder
                .comment("Target propellant charges loaded per shot (always capped to the barrel's max safe charges).")
                .defineInRange("chargesPerShot", 2, 1, 8);
        builder.pop();

        builder.push("gameplay");
        ENABLE_ONBOARD_AMMO_FEEDING = builder
                .comment("Allow train-mounted cannons to pull compatible ammo from chests/vaults on the train.")
                .define("enableOnboardAmmoFeeding", true);
        ENABLE_TRAIN_VELOCITY_INHERITANCE = builder
                .comment("Add the moving train's velocity to fired projectiles.")
                .define("enableTrainVelocityInheritance", true);
        ENABLE_BIG_CANNON_RECOIL = builder
                .comment("Animate barrel recoil kickback when firing heavy big cannons.")
                .define("enableBigCannonRecoil", true);
        builder.pop();

        SPEC = builder.build();
    }

    private RailwayArtilleryConfig() {}
}