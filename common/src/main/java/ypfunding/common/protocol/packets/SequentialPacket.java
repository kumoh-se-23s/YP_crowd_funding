package ypfunding.common.protocol.packets;

import lombok.Getter;
import ypfunding.common.constant.NetworkConstants;
import ypfunding.common.protocol.PacketIO;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

// 분할 전송 조각 공통 형식
// 바디 = 서브헤더 13바이트 [id(4) 순서번호(4) 마지막 여부(1) 조각 최대 길이(2) 데이터 길이(2)] + 데이터
@Getter
public abstract class SequentialPacket implements Packet {

    public static final int SUB_HEADER_SIZE = 13;
    // 조각 하나에 담는 데이터 최대 크기 = 바디 최대(65,535) - 서브헤더(13) = 65,522
    public static final int MAX_DATA_SIZE = NetworkConstants.MAX_BODY_SIZE - SUB_HEADER_SIZE;

    protected int id;            // 전송 번호 (같은 데이터의 조각끼리 같은 값)
    protected int sequenceNum;   // 0부터 시작하는 순서번호
    protected boolean last;      // 마지막 조각 여부
    protected int maxSeqLen;     // 조각 최대 길이 (부호 없는 2바이트로 전송)
    protected byte[] data;

    public static <T extends SequentialPacket> List<T> split(int id, byte[] data, Supplier<T> factory) {
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("빈 데이터는 분할 전송할 수 없습니다.");
        }
        List<T> packets = new ArrayList<>();
        int seq = 0;
        for (int off = 0; off < data.length; off += MAX_DATA_SIZE) {
            int len = Math.min(MAX_DATA_SIZE, data.length - off);
            T packet = factory.get();
            packet.id = id;
            packet.sequenceNum = seq++;
            packet.last = off + len >= data.length;
            packet.maxSeqLen = MAX_DATA_SIZE;
            packet.data = Arrays.copyOfRange(data, off, off + len);
            packets.add(packet);
        }
        return packets;
    }

    @Override
    public void encode(ByteBuffer out) throws IOException {
        out.putInt(id);
        out.putInt(sequenceNum);
        PacketIO.putBoolean(out, last);
        out.putShort((short) maxSeqLen);
        out.putShort((short) data.length);
        out.put(data);
    }

    @Override
    public void decode(ByteBuffer in) throws IOException {
        id = in.getInt();
        sequenceNum = in.getInt();
        last = PacketIO.getBoolean(in);
        maxSeqLen = Short.toUnsignedInt(in.getShort());
        int len = Short.toUnsignedInt(in.getShort());
        if (len > in.remaining()) {
            throw new IllegalArgumentException("잘못된 조각 데이터 길이: " + len);
        }
        data = new byte[len];
        in.get(data);
    }
}
