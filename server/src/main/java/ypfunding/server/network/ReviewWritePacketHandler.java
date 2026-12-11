package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestReviewWritePacket;

// 리뷰·별점 작성 핸들러 [REQUEST 0x0D → RESULT]
public class ReviewWritePacketHandler implements RequestHandler<RequestReviewWritePacket> {

    @Override
    public void handle(RequestEvent event, RequestReviewWritePacket packet) {
        event.getServer().getAppContext().getReviewService()
                .writeReview(event.getLoginUser(), packet.getFundId(), packet.getStar(), packet.getContent());
        event.success();
    }
}
