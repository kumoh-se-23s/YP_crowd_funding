package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

@Getter
@Setter
// 승인 대기 목록·검색 요청 [REQUEST 0x13]
public class RequestPendingProjectsPacket implements RequestPacket {

    private String projectName; // null/빈값이면 전체 PENDING 조회

    @Override
    public void encode(ByteBuffer out) {
        PacketIO.putString(out, projectName);
    }

    @Override
    public void decode(ByteBuffer in) {
        projectName = PacketIO.getString(in);
    }
}