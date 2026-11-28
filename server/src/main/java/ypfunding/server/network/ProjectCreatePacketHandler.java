package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProjectCreatePacket;

import java.util.Collections;

// 프로젝트 등록 신청 핸들러 [REQUEST 0x11 → RESULT]
public class ProjectCreatePacketHandler implements RequestHandler<RequestProjectCreatePacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectCreatePacket packet) {
        event.getServer().getAppContext().getProjectService()
                .createProject(event.getLoginUser(), packet.getProject(), packet.getRewards(), Collections.emptyMap());
        event.success();
    }
}