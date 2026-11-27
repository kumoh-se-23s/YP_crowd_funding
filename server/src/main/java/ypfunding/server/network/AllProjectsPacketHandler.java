package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestAllProjectsPacket;

// 전체 프로젝트 현황 핸들러 [REQUEST 0x1B → RESPONSE 0x0E]
public class AllProjectsPacketHandler implements RequestHandler<RequestAllProjectsPacket> {

    @Override
    public void handle(RequestEvent event, RequestAllProjectsPacket packet) {
        // TODO
    }
}
