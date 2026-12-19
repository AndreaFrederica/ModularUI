package cc.sirrus.muiextra;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;

final class Wire {
    static void write(ByteBuf out, int n) {
        while ((n & ~127) != 0) {
            out.writeByte((n & 127) | 128);
            n >>>= 7;
        }
        out.writeByte(n);
    }
    static int read(ByteBuf in) {
        int n = 0;
        for (int shift = 0; shift <= 28; shift += 7) {
            int b = in.readUnsignedByte();
            if (shift == 28 && b > 15) throw new DecoderException("VarInt overflow");
            n |= (b & 127) << shift;
            if (b < 128) return n;
        }
        throw new DecoderException("Invalid VarInt");
    }
}
