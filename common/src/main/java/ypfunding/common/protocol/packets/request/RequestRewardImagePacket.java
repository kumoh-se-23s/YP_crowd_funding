package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

@Getter
@Setter
// 리워드 이미지 다운로드 요청 [REQUEST 0x18]
public class RequestRewardImagePacket implements RequestPacket {
    private long rewardId;

    @Override
    public void encode(ByteBuffer out) {
        out.putLong(rewardId);
    }

    @Override
    public void decode(ByteBuffer in) {
        rewardId = in.getLong();
    }
}
