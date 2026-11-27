package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestPendingProjectsPacket;

// 승인 대기 목록·검색 핸들러 [REQUEST 0x18 → RESPONSE 0x0D]
public class PendingProjectsPacketHandler implements RequestHandler<RequestPendingProjectsPacket> {

    @Override
    public void handle(RequestEvent event, RequestPendingProjectsPacket packet) {
        // TODO
    }
}
