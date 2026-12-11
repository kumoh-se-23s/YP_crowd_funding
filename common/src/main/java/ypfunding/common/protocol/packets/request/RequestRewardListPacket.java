package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 리워드 목록 요청 [REQUEST 0x09]
@Getter
@Setter
public class RequestRewardListPacket implements RequestPacket {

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
