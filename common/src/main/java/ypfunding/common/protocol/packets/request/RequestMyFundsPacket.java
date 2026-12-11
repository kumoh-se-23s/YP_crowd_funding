package ypfunding.common.protocol.packets.request;

import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 내 후원 내역 요청 [REQUEST 0x0C]
// 보낼 데이터 없음 (서버가 로그인 정보로 사용자를 확인한다)
public class RequestMyFundsPacket implements RequestPacket {

    @Override
    public void encode(ByteBuffer out) {
        // 데이터 없음
    }

    @Override
    public void decode(ByteBuffer in) {
        // 데이터 없음
    }
}
