package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestSupportStatusPacket;

// 프로젝트 후원 현황 핸들러 [REQUEST 0x1C → RESPONSE 0x0F]
public class SupportStatusPacketHandler implements RequestHandler<RequestSupportStatusPacket> {

    @Override
    public void handle(RequestEvent event, RequestSupportStatusPacket packet) {
        // TODO
    }
}
