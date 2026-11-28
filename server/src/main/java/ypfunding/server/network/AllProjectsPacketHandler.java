package ypfunding.server.network;

import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.protocol.packets.request.RequestAllProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponseAllProjectsPacket;
import ypfunding.server.persistence.dao.ProjectsDAO;
import ypfunding.server.persistence.dao.dynamicsql.col.SimpleOrderBySelector;

import java.util.List;

// 전체 프로젝트 현황 핸들러 [REQUEST 0x1B → RESPONSE 0x0E]
public class AllProjectsPacketHandler implements RequestHandler<RequestAllProjectsPacket> {

    @Override
    public void handle(RequestEvent event, RequestAllProjectsPacket packet) {
        List<ProjectQueryDTO> projects = event.getServer().getAppContext().getProjectQueryService()
                .getAllProjects(event.getLoginUser(), new SimpleOrderBySelector(ProjectsDAO.Columns.START_DATE, false));

        ResponseAllProjectsPacket response = new ResponseAllProjectsPacket();
        response.setProjects(projects);
        event.reply(response);
    }
}