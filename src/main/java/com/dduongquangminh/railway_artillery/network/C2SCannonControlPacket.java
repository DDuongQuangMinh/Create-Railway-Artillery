package com.dduongquangminh.railway_artillery.network;

import com.dduongquangminh.railway_artillery.content.cannon.TrainCannonTracker;
import com.dduongquangminh.railway_artillery.content.cannon.TrainMountedCannonEntity;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record C2SCannonControlPacket(
        int cannonEntityId,
        float targetTurretYaw,
        float targetTurretPitch,
        boolean firing,
        boolean release
) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(cannonEntityId);
        buf.writeFloat(targetTurretYaw);
        buf.writeFloat(targetTurretPitch);
        buf.writeBoolean(firing);
        buf.writeBoolean(release);
    }

    public static C2SCannonControlPacket decode(FriendlyByteBuf buf) {
        return new C2SCannonControlPacket(
                buf.readVarInt(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readBoolean()
        );
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;

            Entity entity = player.level().getEntity(cannonEntityId);
            if (!(entity instanceof TrainMountedCannonEntity cannon) || cannon.isRemoved()) {
                return;
            }

            if (release) {
                cannon.releaseGunner(player);
                return;
            }

            // Allow any player aboard the train (seated in any seat OR standing on deck)
            CarriageContraptionEntity playerCarriage = TrainCannonTracker.getBoardedCarriage(player);
            if (playerCarriage == null) {
                return;
            }

            CarriageContraptionEntity cannonCarriage = cannon.getParentCarriage();
            if (!TrainCannonTracker.isSameTrain(playerCarriage, cannonCarriage)) {
                return;
            }

            cannon.handleGunnerInput(player, targetTurretYaw, targetTurretPitch, firing);
        });
        ctx.setPacketHandled(true);
    }
}