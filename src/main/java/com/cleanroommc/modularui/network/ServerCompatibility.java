package com.cleanroommc.modularui.network;

import com.cleanroommc.modularui.ModularUI;

import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import net.minecraftforge.fml.relauncher.Side;

import io.netty.buffer.ByteBuf;

import java.util.concurrent.atomic.AtomicReference;

public final class ServerCompatibility {

    // REGISTER precedes ServerHello. Only the client receives server capabilities.
    // Keep the manager identity so a late disconnect cannot clear a new session.
    private static final AtomicReference<NetworkManager> peer = new AtomicReference<>();

    @SubscribeEvent
    public void registration(FMLNetworkEvent.CustomPacketRegistrationEvent<?> event) {
        if (event.getSide() != Side.CLIENT || !event.getRegistrations().contains(ModularUI.ID)) return;
        if ("REGISTER".equals(event.getOperation())) {
            peer.set(event.getManager());
        } else if ("UNREGISTER".equals(event.getOperation())) {
            peer.compareAndSet(event.getManager(), null);
        }
    }

    @SubscribeEvent
    public void connected(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        NetworkManager manager = event.getManager();
        if (event.isLocal()) {
            peer.set(manager);
        } else {
            peer.updateAndGet(previous -> previous == manager ? previous : null);
        }
        ModularUI.LOGGER.info("ModularUI server support: {}", enabled() ? "enabled" : "client-only");
    }

    @SubscribeEvent
    public void disconnected(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        peer.compareAndSet(event.getManager(), null);
    }

    public static boolean enabled() {
        return FMLLaunchHandler.side() == Side.SERVER || peer.get() != null;
    }

    // Invoked by PacketByteBufferVisitor in PacketBuffer and Forge PacketUtil.
    public static ByteBuf writeCount(PacketBuffer buffer, int count) {
        return enabled() ? buffer.writeVarInt(count) : buffer.writeByte(count);
    }

    public static int readCount(PacketBuffer buffer) {
        return enabled() ? buffer.readVarInt() : buffer.readByte();
    }
}
