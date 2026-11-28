package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProjectApprovePacket;

// 프로젝트 승인 핸들러 [REQUEST 0x19 → RESULT]
public class ProjectApprovePacketHandler implements RequestHandler<RequestProjectApprovePacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectApprovePacket packet) {
        event.getServer().getAppContext().getAdminService()
                .approveProject(event.getLoginUser(), packet.getProjectId());
        event.success();
    }
}