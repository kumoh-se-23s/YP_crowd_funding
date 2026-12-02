package ypfunding.common.protocol.packets;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.constant.NetworkConstants;
import ypfunding.common.protocol.PacketManager;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class SequentialPacket implements RequestPacket {

    @Getter
    @Setter
    protected int id;

    @Setter
    protected int sequenceNum;

    @Setter
    protected boolean isLast;

    @Setter
    protected short maxSeqLen;

    @Setter
    protected byte[] data;



    public static List<SequentialPacket> makeRequestPackets(int id, byte[] data) {
        List<SequentialPacket> packets = new ArrayList<>();
        int maxSeqLen = NetworkConstants.MAX_PAYLOAD_SIZE - 13; //id(4) + sequenceNum(4) + isLast(1) + dataLen(2) + maxSeqLen(2)

        for (int i = 0; i * maxSeqLen < data.length; ++i) {

            int partialLen = maxSeqLen;
            boolean isLast = false;
            if (i * maxSeqLen + maxSeqLen >= data.length) {
                partialLen = data.length - maxSeqLen * i;
                isLast = true;
            }
            byte[] partial = new byte[partialLen];

            System.arraycopy(data, i * maxSeqLen, partial, 0, partialLen);
            SequentialPacket pkt = new SequentialPacket();
            pkt.id = id;
            pkt.sequenceNum = i;
            pkt.isLast = isLast;
            pkt.maxSeqLen = (short)maxSeqLen;
            pkt.data = partial;
            packets.add(pkt);
        }

        return packets;
    }


    @Override
    public void encode(ByteBuffer out) throws IOException {
        out.putInt(id);
        out.putInt(sequenceNum);
        out.put(isLast ? (byte) 1 : (byte) 0);
        out.putShort(maxSeqLen);
        out.putShort((short)data.length);
        out.put(data);
    }

    @Override
    public void decode(ByteBuffer in) throws IOException {
        id = in.getInt();
        sequenceNum = in.getInt();
        isLast = in.get() == 1;
        maxSeqLen = in.getShort();
        int len = in.getShort();
        data = new byte[len];
        in.get(data);
    }
}
