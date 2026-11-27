package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProjectResubmitPacket;

// 반려 프로젝트 재신청 핸들러 [REQUEST 0x12 → RESULT]
public class ProjectResubmitPacketHandler implements RequestHandler<RequestProjectResubmitPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectResubmitPacket packet) {
        // TODO
    }
}
