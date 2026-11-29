package ypfunding.common.protocol.packets.response;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.ResponsePacket;

import java.nio.ByteBuffer;

// 좋아요 토글 응답 [RESPONSE 0x09]
@Getter
@Setter
public class ResponseLikeTogglePacket implements ResponsePacket {

    private boolean liked;      // 토글 후 상태: true = 좋아요 눌림, false = 취소됨

    @Override
    public void encode(ByteBuffer out) {
        PacketIO.putBoolean(out, liked);
    }

    @Override
    public void decode(ByteBuffer in) {
        liked = PacketIO.getBoolean(in);
    }
}
