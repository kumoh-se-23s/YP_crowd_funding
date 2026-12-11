package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

@Getter
@Setter
// 펀딩 현황 요청 [REQUEST 0x12]
public class RequestFundingStatusPacket implements RequestPacket {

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
