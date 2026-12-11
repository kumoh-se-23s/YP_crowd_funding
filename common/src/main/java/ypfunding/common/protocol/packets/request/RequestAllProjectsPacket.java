package ypfunding.common.protocol.packets.request;

import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

// 전체 프로젝트 현황 요청 [REQUEST 0x16] (DATA 없음)
public class RequestAllProjectsPacket implements RequestPacket {

    @Override
    public void encode(ByteBuffer out) {
    }

    @Override
    public void decode(ByteBuffer in) {
    }
}
