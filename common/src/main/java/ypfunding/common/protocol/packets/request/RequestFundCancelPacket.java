package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 후원 취소 요청 [REQUEST 0x0D]
@Getter
@Setter
public class RequestFundCancelPacket implements RequestPacket {

    private long fundId;
    private String content;     // 취소 사유 (필수, 검증은 서비스에서)

    @Override
    public void encode(ByteBuffer out) {
        out.putLong(fundId);
        PacketIO.putString(out, content);
    }

    @Override
    public void decode(ByteBuffer in) {
        fundId = in.getLong();
        content = PacketIO.getString(in);
    }
}
