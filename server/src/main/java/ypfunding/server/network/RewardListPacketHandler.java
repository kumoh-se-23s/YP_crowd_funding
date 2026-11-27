package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestRewardListPacket;

// 리워드 목록 핸들러 [REQUEST 0x0A → RESPONSE 0x06]
public class RewardListPacketHandler implements RequestHandler<RequestRewardListPacket> {

    @Override
    public void handle(RequestEvent event, RequestRewardListPacket packet) {
        // TODO
    }
}
