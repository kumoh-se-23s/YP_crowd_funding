package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestMyFundsPacket;

// 내 후원 내역 핸들러 [REQUEST 0x0E → RESPONSE 0x08]
public class MyFundsPacketHandler implements RequestHandler<RequestMyFundsPacket> {

    @Override
    public void handle(RequestEvent event, RequestMyFundsPacket packet) {
        // TODO
    }
}
