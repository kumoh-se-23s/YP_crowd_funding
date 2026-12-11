package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 프로젝트 승인 요청 [REQUEST 0x14]
@Getter
@Setter
public class RequestProjectApprovePacket implements RequestPacket {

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