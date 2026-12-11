package ypfunding.server.network;

import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.protocol.packets.request.RequestMyProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponseMyProjectsPacket;
import ypfunding.server.persistence.dao.ProjectsDAO;
import ypfunding.server.persistence.dao.dynamicsql.col.SimpleOrderBySelector;
import ypfunding.server.service.ProjectQueryService;

import java.util.List;

// 내 프로젝트 목록·검색 핸들러 [REQUEST 0x11 → RESPONSE 0x08]
public class MyProjectsPacketHandler implements RequestHandler<RequestMyProjectsPacket> {

    @Override
    public void handle(RequestEvent event, RequestMyProjectsPacket packet) {
        ProjectQueryService queryService = event.getServer().getAppContext().getProjectQueryService();
        SimpleOrderBySelector sort = new SimpleOrderBySelector(ProjectsDAO.Columns.PROJECT_ID, true);

        List<ProjectQueryDTO> projects = (packet.getProjectName() != null && !packet.getProjectName().isBlank())
                ? queryService.getMyProjectsForName(
                event.getLoginUser(), packet.getProjectName(), packet.getApprovalStatus(), packet.getFundingStatus(), sort)
                : queryService.getMyProjects(
                event.getLoginUser(), packet.getApprovalStatus(), packet.getFundingStatus(), sort);

        ResponseMyProjectsPacket response = new ResponseMyProjectsPacket();
        response.setProjects(projects);
        event.reply(response);
    }
}