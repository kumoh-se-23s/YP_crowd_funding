package ypfunding.common.protocol.packets;

import java.io.IOException;
import java.nio.ByteBuffer;

public abstract class RequestSequencePacket implements RequestPacket {

    protected int sequenceNum;
    protected boolean isLast;

    protected RequestSequencePacket(int sequenceNum, boolean isLast) {
        this.sequenceNum = sequenceNum;
        this.isLast = isLast;
    }

    @Override
    public void encode(ByteBuffer out) throws IOException {
        out.putInt(sequenceNum);
        out.put(isLast ? (byte)1 : (byte)0);
    }

    @Override
    public void decode(ByteBuffer in) throws IOException {
        sequenceNum = in.getInt();
        isLast = in.get() == 1;
    }
}
