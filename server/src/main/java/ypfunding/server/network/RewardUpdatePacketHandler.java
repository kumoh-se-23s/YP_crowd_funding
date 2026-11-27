package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestRewardUpdatePacket;

// 리워드 수정 핸들러 [REQUEST 0x14 → RESULT]
public class RewardUpdatePacketHandler implements RequestHandler<RequestRewardUpdatePacket> {

    @Override
    public void handle(RequestEvent event, RequestRewardUpdatePacket packet) {
        // TODO
    }
}
