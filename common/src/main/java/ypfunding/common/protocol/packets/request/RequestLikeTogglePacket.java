package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 좋아요 토글 요청 [REQUEST 0x10]
@Getter
@Setter
public class RequestLikeTogglePacket implements RequestPacket {

    private long projectId;

    @Override
    public void encode(ByteBuffer out) {
        out.putLong(projectId);
    }

    @Override
    public void decode(ByteBuffer in) {
        projectId = in.getLong();
    }
}
