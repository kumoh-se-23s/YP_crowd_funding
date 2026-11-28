package ypfunding.server.network;

import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.protocol.packets.request.RequestPendingProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponsePendingProjectsPacket;
import ypfunding.server.persistence.dao.ProjectsDAO;
import ypfunding.server.persistence.dao.dynamicsql.col.SimpleOrderBySelector;
import ypfunding.server.service.ProjectQueryService;

import java.util.List;

// 승인 대기 목록·검색 핸들러 [REQUEST 0x18 → RESPONSE 0x0D]
public class PendingProjectsPacketHandler implements RequestHandler<RequestPendingProjectsPacket> {

    @Override
    public void handle(RequestEvent event, RequestPendingProjectsPacket packet) {
        ProjectQueryService queryService = event.getServer().getAppContext().getProjectQueryService();
        SimpleOrderBySelector sort = new SimpleOrderBySelector(ProjectsDAO.Columns.PROJECT_ID, true);

        List<ProjectQueryDTO> projects = (packet.getProjectName() != null && !packet.getProjectName().isBlank())
                ? queryService.searchPendingProjects(event.getLoginUser(), packet.getProjectName(), sort)
                : queryService.getAllPendingProjects(event.getLoginUser(), sort);

        ResponsePendingProjectsPacket response = new ResponsePendingProjectsPacket();
        response.setProjects(projects);
        event.reply(response);
    }
}