package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestFundingStatusPacket;

// 펀딩 현황 핸들러 [REQUEST 0x16 → RESPONSE 0x0B]
public class FundingStatusPacketHandler implements RequestHandler<RequestFundingStatusPacket> {

    @Override
    public void handle(RequestEvent event, RequestFundingStatusPacket packet) {
        // TODO
    }
}
