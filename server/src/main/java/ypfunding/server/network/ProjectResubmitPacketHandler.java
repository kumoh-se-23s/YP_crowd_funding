package ypfunding.server.network;

import ypfunding.common.dto.ImageDTO;
import ypfunding.common.protocol.packets.request.RequestProjectResubmitPacket;

import java.util.Map;

// 반려 프로젝트 재신청 핸들러 [REQUEST 0x12 → RESULT]
public class ProjectResubmitPacketHandler implements RequestHandler<RequestProjectResubmitPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectResubmitPacket packet) {
        // 이 요청 직전에 같은 연결로 받은 이미지 조각 (리워드 순번 → 이미지)
        Map<Integer, ImageDTO> images = event.getImageUploads().takeAll();
        event.getServer().getAppContext().getProjectService()
                .resubmitRejectedProject(event.getLoginUser(), packet.getProject(), packet.getRewards(), images);
        event.success();
    }
}