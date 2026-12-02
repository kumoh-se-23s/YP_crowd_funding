package ypfunding.common.protocol.packets.request;

import ypfunding.common.protocol.PacketManager;
import ypfunding.common.protocol.packets.RequestSequencePacket;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class RequestImagePacket extends RequestSequencePacket {

    private byte[] data;

    private RequestImagePacket(int sequenceNum, boolean isLast, byte[] data) {
        super(sequenceNum, isLast);
        this.data = data;
    }

    public static List<RequestImagePacket> makeRequestPackets(byte[] data){
        List<RequestImagePacket> packets = new ArrayList<>();
        int sequenceLen = PacketManager.MAX_PAYLOAD_SIZE - 4;

        for(int i = 0; i * sequenceLen < data.length; ++i){

            int partialLen = sequenceLen;
            boolean isLast = false;
            if(i * sequenceLen + sequenceLen >= data.length){
                partialLen = data.length - sequenceLen * i;
                isLast = true;
            }
            byte[] partial = new byte[partialLen];

            System.arraycopy(data, i * sequenceLen, partial, 0, partialLen);
            packets.add(new RequestImagePacket(i, isLast, partial));
        }

        return packets;
    }

    @Override
    public void encode(ByteBuffer out) throws IOException {
        super.encode(out);
        out.putInt(data.length);
        out.put(data);
    }

    @Override
    public void decode(ByteBuffer in) throws IOException {
        super.decode(in);
        int len = in.getInt();
        data = new byte[len];
        in.get(data);
    }
}
