package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 프로젝트 거절(사유) 요청 [REQUEST 0x15]
@Getter
@Setter
public class RequestProjectRejectPacket implements RequestPacket {

    private long projectId;
    private String reason;

    @Override
    public void encode(ByteBuffer out) {
        out.putLong(projectId);
        PacketIO.putString(out, reason);
    }

    @Override
    public void decode(ByteBuffer in) {
        projectId = in.getLong();
        reason = PacketIO.getString(in);
    }
}