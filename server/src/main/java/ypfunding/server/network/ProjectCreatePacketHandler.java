package ypfunding.server.network;

import ypfunding.common.dto.ImageDTO;
import ypfunding.common.protocol.packets.request.RequestProjectCreatePacket;

import java.util.Map;

// 프로젝트 등록 신청 핸들러 [REQUEST 0x0F → RESULT]
public class ProjectCreatePacketHandler implements RequestHandler<RequestProjectCreatePacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectCreatePacket packet) {
        // 이 요청 직전에 같은 연결로 받은 이미지 조각 (리워드 순번 → 이미지)
        Map<Integer, ImageDTO> images = event.getImageUploads().takeAll();
        event.getServer().getAppContext().getProjectService()
                .createProject(event.getLoginUser(), packet.getProject(), packet.getRewards(), images);
        event.success();
    }
}