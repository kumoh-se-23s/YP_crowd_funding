package ypfunding.common.protocol.packets.request;

import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 승인 대기 목록·검색 요청 [REQUEST 0x18]
public class RequestPendingProjectsPacket implements RequestPacket {

    @Override
    public void encode(ByteBuffer out) {
        // TODO
    }

    @Override
    public void decode(ByteBuffer in) {
        // TODO
    }
}
