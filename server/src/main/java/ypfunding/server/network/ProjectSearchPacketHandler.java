package ypfunding.server.network;

import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.protocol.packets.request.RequestProjectSearchPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectSearchPacket;

import java.util.List;

// 프로젝트명 검색 핸들러 [REQUEST 0x07 → RESPONSE 0x03]
public class ProjectSearchPacketHandler implements RequestHandler<RequestProjectSearchPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectSearchPacket packet) {
        String projectName = packet.getProjectName() == null ? "" : packet.getProjectName().trim();
        List<ProjectQueryDTO> projects = event.getServer().getAppContext().getProjectQueryService()
                .searchActiveProjects(event.getLoginUser(), projectName,
                        SupporterSorts.of(packet.getSortType(), packet.isAscending()));

        ResponseProjectSearchPacket response = new ResponseProjectSearchPacket();
        response.setProjects(projects);
        event.reply(response);
    }
}
