package ypfunding.common.protocol.packets.request;

import ypfunding.common.protocol.packets.RequestPacket;

import java.io.IOException;
import java.nio.ByteBuffer;

public class RequestImagePacket implements RequestPacket {
    int id;
    byte[] data;

    private RequestImagePacket(int id, byte[] data) {
        this.id = id;
        this.data = data;
    }

    @Override
    public void encode(ByteBuffer out) throws IOException {
        out.putInt(this.id);
        out.putInt(this.data.length);
        out.put(this.data);
    }

    @Override
    public void decode(ByteBuffer in) throws IOException {
        this.id = in.getInt();
        int len = in.getInt();
        this.data = new byte[len];
        in.get(this.data);
    }
}
