package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProjectRejectPacket;

// 프로젝트 거절(사유) 핸들러 [REQUEST 0x1A → RESULT]
public class ProjectRejectPacketHandler implements RequestHandler<RequestProjectRejectPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectRejectPacket packet) {
        // TODO
    }
}
