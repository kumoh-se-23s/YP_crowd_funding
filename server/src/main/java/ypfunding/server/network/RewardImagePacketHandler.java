package ypfunding.server.network;

import ypfunding.common.dto.ImageDTO;
import ypfunding.common.protocol.ImageTransfer;
import ypfunding.common.protocol.packets.request.RequestRewardImagePacket;
import ypfunding.common.protocol.packets.response.ResponseImageChunkPacket;

// 리워드 이미지 다운로드 핸들러 [REQUEST 0x18 → RESPONSE 0x0C 조각 여러 개 | RESULT FAILED]
public class RewardImagePacketHandler implements RequestHandler<RequestRewardImagePacket> {
    @Override
    public void handle(RequestEvent event, RequestRewardImagePacket packet) {
        ImageDTO image = event.getServer().getAppContext().getRewardService()
                .getRewardImage(event.getLoginUser(), packet.getRewardId());
        if (image == null) {
            event.fail("이미지가 등록되지 않은 리워드입니다.");
            return;
        }
        // 조각을 순서대로 이어서 보냄
        for (ResponseImageChunkPacket chunk : ImageTransfer.toResponseChunks((int) packet.getRewardId(), image)) {
            event.reply(chunk);
        }
    }
}
