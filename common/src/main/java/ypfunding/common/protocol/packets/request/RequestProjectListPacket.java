package ypfunding.common.protocol.packets.request;

import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 프로젝트 목록 요청 [REQUEST 0x05]
// 보낼 데이터 없음 (서버가 최신순으로 진행 중·마감 프로젝트를 돌려준다)
public class RequestProjectListPacket implements RequestPacket {

    @Override
    public void encode(ByteBuffer out) {
        // 데이터 없음
    }

    @Override
    public void decode(ByteBuffer in) {
        // 데이터 없음
    }
}
