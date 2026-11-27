package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestMyProjectsPacket;

// 내 프로젝트 목록·검색 핸들러 [REQUEST 0x15 → RESPONSE 0x0A]
public class MyProjectsPacketHandler implements RequestHandler<RequestMyProjectsPacket> {

    @Override
    public void handle(RequestEvent event, RequestMyProjectsPacket packet) {
        // TODO
    }
}
