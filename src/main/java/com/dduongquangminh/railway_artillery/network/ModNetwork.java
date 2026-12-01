package com.dduongquangminh.railway_artillery.network;

import com.dduongquangminh.railway_artillery.RailwayArtillery;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(RailwayArtillery.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int nextId = 0;

    private ModNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(
                nextId++,
                C2SCannonControlPacket.class,
                C2SCannonControlPacket::encode,
                C2SCannonControlPacket::decode,
                C2SCannonControlPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
    }
}