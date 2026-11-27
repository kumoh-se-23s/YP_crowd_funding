package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestMyInfoPacket;

// 내 정보 조회 핸들러 [REQUEST 0x03 → RESPONSE 0x01]
public class MyInfoPacketHandler implements RequestHandler<RequestMyInfoPacket> {

    @Override
    public void handle(RequestEvent event, RequestMyInfoPacket packet) {
        // TODO
    }
}
