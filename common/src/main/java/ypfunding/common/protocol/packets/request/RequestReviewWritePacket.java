package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 리뷰·별점 작성 요청 [REQUEST 0x0D]
@Getter
@Setter
public class RequestReviewWritePacket implements RequestPacket {

    private long fundId;
    private int star;
    private String content;     // 선택 (null 가능)

    @Override
    public void encode(ByteBuffer out) {
        out.putLong(fundId);
        out.putInt(star);
        PacketIO.putString(out, content);
    }

    @Override
    public void decode(ByteBuffer in) {
        fundId = in.getLong();
        star = in.getInt();
        content = PacketIO.getString(in);
    }
}
