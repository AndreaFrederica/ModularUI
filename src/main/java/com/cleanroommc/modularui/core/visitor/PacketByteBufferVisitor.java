package com.cleanroommc.modularui.core.visitor;

import net.minecraftforge.fml.relauncher.FMLLaunchHandler;

import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Route ItemStack counts through the negotiated codec without changing the operand stack.
 */
public class PacketByteBufferVisitor extends ClassVisitor implements Opcodes {

    public static final String PACKET_BUFFER_CLASS = "net.minecraft.network.PacketBuffer";
    public static final String PACKET_UTIL_CLASS = "net.minecraftforge.common.util.PacketUtil";
    private static final String WRITE_ITEMSTACK_METHOD = FMLLaunchHandler.isDeobfuscatedEnvironment() ? "writeItemStack" : "func_150788_a";
    private static final String READ_ITEMSTACK_METHOD = FMLLaunchHandler.isDeobfuscatedEnvironment() ? "readItemStack" : "func_150791_c";
    private static final String WRITE_ITEMSTACK_FROM_CLIENT_TO_SERVER_METHOD = "writeItemStackFromClientToServer";
    private static final String CODEC = "com/cleanroommc/modularui/network/ServerCompatibility";

    public PacketByteBufferVisitor(ClassVisitor cv) {
        super(ASM5, cv);
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
        MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
        if (WRITE_ITEMSTACK_METHOD.equals(name) ||
                READ_ITEMSTACK_METHOD.equals(name) ||
                WRITE_ITEMSTACK_FROM_CLIENT_TO_SERVER_METHOD.equals(name)) {
            return new ReadWriteItemStackVisitor(mv);
        }
        return mv;
    }

    private static class ReadWriteItemStackVisitor extends MethodVisitor {

        public ReadWriteItemStackVisitor(MethodVisitor mv) {
            super(ASM5, mv);
        }

        @Override
        public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
            if ("writeByte".equals(name) && "(I)Lio/netty/buffer/ByteBuf;".equals(desc)) {
                super.visitMethodInsn(INVOKESTATIC, CODEC, "writeCount",
                        "(Lnet/minecraft/network/PacketBuffer;I)Lio/netty/buffer/ByteBuf;", false);
            } else if ("readByte".equals(name) && "()B".equals(desc)) {
                super.visitMethodInsn(INVOKESTATIC, CODEC, "readCount", "(Lnet/minecraft/network/PacketBuffer;)I", false);
            } else {
                super.visitMethodInsn(opcode, owner, name, desc, itf);
            }
        }
    }
}
