package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProjectFundersPacket;

// 프로젝트별 후원자 목록 핸들러 [REQUEST 0x17 → RESPONSE 0x0C]
public class ProjectFundersPacketHandler implements RequestHandler<RequestProjectFundersPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectFundersPacket packet) {
        // TODO
    }
}
