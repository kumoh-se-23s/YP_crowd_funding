package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestReviewListPacket;

// 프로젝트 리뷰 목록 핸들러 [REQUEST 0x0B → RESPONSE 0x07]
public class ReviewListPacketHandler implements RequestHandler<RequestReviewListPacket> {

    @Override
    public void handle(RequestEvent event, RequestReviewListPacket packet) {
        // TODO
    }
}
