package ypfunding.common.protocol.packets;


import ypfunding.common.constant.NetworkConstants;
import ypfunding.common.protocol.PacketManager;

import java.nio.ByteBuffer;

public class SequentialPacketResolver {

    private byte[] data = new byte[0];
    private boolean[] isReceived = new boolean[0];
    private int id = -1;
    private int determinedLen = -1;
    private int receivedLen = 0;
    private int bufferSize = 0;

    public SequentialPacketResolver() {

    }

    public void receive(SequentialPacket pkt) {

        if(id == -1){
            id = pkt.id;
        }else if(id != pkt.id){
            throw new IllegalStateException("Packet id is not matched");
        }

        int seqNum = pkt.sequenceNum;
        int off = seqNum * pkt.maxSeqLen;
        if (pkt.isLast) {
            determinedLen = pkt.sequenceNum + 1;
        }

        if (off + pkt.data.length > data.length) {
            byte[] tmp = new byte[Math.max(off + pkt.data.length, bufferSize * 2)];
            System.arraycopy(data, 0, tmp, 0, data.length);
            data = tmp;
        }
        if(seqNum >= isReceived.length){
            boolean[] tmp = new boolean[Math.max(seqNum + 1, isReceived.length * 2)];
            System.arraycopy(isReceived, 0, tmp, 0, isReceived.length);
            isReceived = tmp;
        }

        if(isReceived[seqNum]){
            throw new IllegalStateException("Packet is already received");
        }else{
            isReceived[seqNum] = true;
        }

        System.arraycopy(pkt.data, 0, data, off, pkt.data.length);

        bufferSize += pkt.data.length;
        ++receivedLen;
    }


    public boolean isFullyReceived(){
        return determinedLen == receivedLen;
    }

    public ByteBuffer merge() {
        if (determinedLen == -1 || !isFullyReceived()) {
            throw new IllegalStateException("Packet is not fully received");
        }
        ByteBuffer bb = ByteBuffer.allocate(bufferSize + 8);
        bb.putInt(id);
        bb.putInt(bufferSize);
        bb.put(data, 0, bufferSize);
        bb.flip();
        return bb;
    }

}
