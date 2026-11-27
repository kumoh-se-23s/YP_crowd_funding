package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProjectCreatePacket;

// 프로젝트 등록 신청 핸들러 [REQUEST 0x11 → RESULT]
public class ProjectCreatePacketHandler implements RequestHandler<RequestProjectCreatePacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectCreatePacket packet) {
        // TODO
    }
}
