package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestReviewWritePacket;

// 리뷰·별점 작성 핸들러 [REQUEST 0x0F → RESULT]
public class ReviewWritePacketHandler implements RequestHandler<RequestReviewWritePacket> {

    @Override
    public void handle(RequestEvent event, RequestReviewWritePacket packet) {
        // TODO
    }
}
