package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestLikeTogglePacket;

// 좋아요 토글 핸들러 [REQUEST 0x10 → RESPONSE 0x09]
public class LikeTogglePacketHandler implements RequestHandler<RequestLikeTogglePacket> {

    @Override
    public void handle(RequestEvent event, RequestLikeTogglePacket packet) {
        // TODO
    }
}
