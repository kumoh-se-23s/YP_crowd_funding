package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProjectSearchPacket;

// 프로젝트명 검색 핸들러 [REQUEST 0x07 → RESPONSE 0x03]
public class ProjectSearchPacketHandler implements RequestHandler<RequestProjectSearchPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectSearchPacket packet) {
        // TODO
    }
}
