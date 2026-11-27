package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestAdminListPacket;

// 관리자 목록 핸들러 [REQUEST 0x1D → RESPONSE 0x10]
public class AdminListPacketHandler implements RequestHandler<RequestAdminListPacket> {

    @Override
    public void handle(RequestEvent event, RequestAdminListPacket packet) {
        // TODO
    }
}
