package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProjectFilterPacket;

// 카테고리·진행 상태 조회 핸들러 [REQUEST 0x08 → RESPONSE 0x04]
public class ProjectFilterPacketHandler implements RequestHandler<RequestProjectFilterPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectFilterPacket packet) {
        // TODO
    }
}
