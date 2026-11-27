package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProjectDetailPacket;

// 프로젝트 상세 핸들러 [REQUEST 0x09 → RESPONSE 0x05]
public class ProjectDetailPacketHandler implements RequestHandler<RequestProjectDetailPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectDetailPacket packet) {
        // TODO
    }
}
