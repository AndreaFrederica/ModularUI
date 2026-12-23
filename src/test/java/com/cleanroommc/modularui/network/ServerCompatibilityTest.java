package com.cleanroommc.modularui.network;

import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ServerCompatibilityTest {

    private final ServerCompatibility events = new ServerCompatibility();

    private void registration(NetworkManager manager, String channel, String operation) {
        events.registration(new FMLNetworkEvent.CustomPacketRegistrationEvent<>(manager,
                Collections.singleton(channel), operation, Side.CLIENT, net.minecraft.network.play.INetHandlerPlayClient.class));
    }

    private void checkCount(boolean extended) {
        PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
        try {
            ServerCompatibility.writeCount(buffer, 128);
            assertEquals(extended ? 2 : 1, buffer.readableBytes());
            buffer.writeInt(1234);
            assertEquals(extended ? 128 : -128, ServerCompatibility.readCount(buffer));
            assertEquals(1234, buffer.readInt());
        } finally {
            buffer.release();
        }
    }

    @Test
    void followsServerRegistrationsAcrossReconnects() {
        NetworkManager first = new NetworkManager(EnumPacketDirection.CLIENTBOUND);
        NetworkManager second = new NetworkManager(EnumPacketDirection.CLIENTBOUND);
        try {
            registration(first, "other", "REGISTER");
            checkCount(false);
            registration(first, "modularui", "REGISTER");
            checkCount(true);
            registration(first, "other", "REGISTER");
            checkCount(true);
            registration(first, "modularui", "UNREGISTER");
            checkCount(false);
            registration(second, "modularui", "REGISTER");
            events.disconnected(new FMLNetworkEvent.ClientDisconnectionFromServerEvent(first));
            checkCount(true);
            events.disconnected(new FMLNetworkEvent.ClientDisconnectionFromServerEvent(second));
            checkCount(false);
        } finally {
            events.disconnected(new FMLNetworkEvent.ClientDisconnectionFromServerEvent(first));
            events.disconnected(new FMLNetworkEvent.ClientDisconnectionFromServerEvent(second));
        }
    }
}
