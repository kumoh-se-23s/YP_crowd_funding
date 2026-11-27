package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProjectListPacket;

// 프로젝트 목록 핸들러 [REQUEST 0x06 → RESPONSE 0x02]
public class ProjectListPacketHandler implements RequestHandler<RequestProjectListPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectListPacket packet) {
        // TODO
    }
}
