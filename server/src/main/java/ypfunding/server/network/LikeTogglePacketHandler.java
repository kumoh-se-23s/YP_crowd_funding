package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestLikeTogglePacket;
import ypfunding.common.protocol.packets.response.ResponseLikeTogglePacket;

// 좋아요 토글 핸들러 [REQUEST 0x10 → RESPONSE 0x09]
public class LikeTogglePacketHandler implements RequestHandler<RequestLikeTogglePacket> {

    @Override
    public void handle(RequestEvent event, RequestLikeTogglePacket packet) {
        boolean liked = event.getServer().getAppContext().getLikeService()
                .toggle(event.getLoginUser(), packet.getProjectId());

        ResponseLikeTogglePacket response = new ResponseLikeTogglePacket();
        response.setLiked(liked);
        event.reply(response);
    }
}
