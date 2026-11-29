package ypfunding.server.network;

import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.protocol.packets.request.RequestProjectListPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectListPacket;

import java.util.List;

// 프로젝트 목록 핸들러 [REQUEST 0x06 → RESPONSE 0x02]
public class ProjectListPacketHandler implements RequestHandler<RequestProjectListPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectListPacket packet) {
        List<ProjectQueryDTO> projects = event.getServer().getAppContext().getProjectQueryService()
                .getAllActiveOrEndedProjectsRecent(event.getLoginUser());

        ResponseProjectListPacket response = new ResponseProjectListPacket();
        response.setProjects(projects);
        event.reply(response);
    }
}
