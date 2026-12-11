package ypfunding.server.network;

import ypfunding.common.dto.ProjectDetailDTO;
import ypfunding.common.protocol.packets.request.RequestProjectDetailPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectDetailPacket;

// 프로젝트 상세 핸들러 [REQUEST 0x08 → RESPONSE 0x04]
public class ProjectDetailPacketHandler implements RequestHandler<RequestProjectDetailPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectDetailPacket packet) {
        ProjectDetailDTO detail = event.getServer().getAppContext().getProjectService()
                .getProjectDetail(event.getLoginUser(), packet.getProjectId());
        event.getServer().getAppContext().getLikeService().fillLikeInfo(event.getLoginUser(), detail);
        ResponseProjectDetailPacket response = new ResponseProjectDetailPacket();
        response.setDetail(detail);
        event.reply(response);
    }
}