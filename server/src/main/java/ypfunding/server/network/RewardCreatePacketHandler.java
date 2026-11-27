package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestRewardCreatePacket;

// 리워드 추가 핸들러 [REQUEST 0x13 → RESULT]
public class RewardCreatePacketHandler implements RequestHandler<RequestRewardCreatePacket> {

    @Override
    public void handle(RequestEvent event, RequestRewardCreatePacket packet) {
        // TODO
    }
}
