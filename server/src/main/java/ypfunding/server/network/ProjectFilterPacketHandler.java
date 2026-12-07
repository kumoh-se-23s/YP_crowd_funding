package ypfunding.server.network;

import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.protocol.packets.request.RequestProjectFilterPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectFilterPacket;
import ypfunding.common.type.ProjectFundingStatus;
import ypfunding.server.auth.LoginUser;
import ypfunding.server.persistence.dao.dynamicsql.col.SimpleOrderBySelector;
import ypfunding.server.service.ProjectQueryService;

import java.util.List;

// 카테고리·진행 상태 조회 핸들러 [REQUEST 0x08 → RESPONSE 0x04]
public class ProjectFilterPacketHandler implements RequestHandler<RequestProjectFilterPacket> {

    @Override
    public void handle(RequestEvent event, RequestProjectFilterPacket packet) {
        ProjectQueryService queryService = event.getServer().getAppContext().getProjectQueryService();
        LoginUser user = event.getLoginUser();
        SimpleOrderBySelector sort = SupporterSorts.of(packet.getSortType(), packet.isAscending());

        List<ProjectQueryDTO> projects;
        Boolean ongoing = packet.getOngoing();
        if (ongoing == null) {
            // 진행 상태 전체: 진행 중·마감 전체에서 카테고리만 거른다
            projects = queryService.getAllActiveOrEndedProjects(user, sort).stream()
                    .filter(p -> packet.getCategory() == null || p.getCategoryName() == packet.getCategory())
                    .toList();
        } else if (packet.getCategory() != null) {
            projects = ongoing
                    ? queryService.filterActiveProjects(user, packet.getCategory(), sort)
                    : queryService.filterEndedProjects(user, packet.getCategory(), sort);
        } else if (ongoing) {
            // 전체 카테고리 + 진행 중: 이름 조건 없는 진행 중 검색과 같다
            projects = queryService.searchActiveProjects(user, "", sort);
        } else {
            // 전체 카테고리 + 마감: 진행 중·마감 전체에서 마감된 것만 남긴다
            projects = queryService.getAllActiveOrEndedProjects(user, sort).stream()
                    .filter(p -> p.getProjectFundingStatus() != ProjectFundingStatus.ONGOING)
                    .toList();
        }

        ResponseProjectFilterPacket response = new ResponseProjectFilterPacket();
        response.setProjects(projects);
        event.reply(response);
    }
}
