package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestFundCancelPacket;

// 후원 취소 핸들러 [REQUEST 0x0D → RESULT]
public class FundCancelPacketHandler implements RequestHandler<RequestFundCancelPacket> {

    @Override
    public void handle(RequestEvent event, RequestFundCancelPacket packet) {
        // TODO
    }
}
