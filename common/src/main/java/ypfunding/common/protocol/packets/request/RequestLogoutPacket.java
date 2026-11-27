package ypfunding.common.protocol.packets.request;

import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 로그아웃 요청 [REQUEST 0x02] (DATA 없음)
public class RequestLogoutPacket implements RequestPacket {

    @Override
    public void encode(ByteBuffer out) {
        // DATA 없음
    }

    @Override
    public void decode(ByteBuffer in) {
        // DATA 없음
    }
}
