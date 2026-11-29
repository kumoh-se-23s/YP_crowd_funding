package ypfunding.server.network;

import ypfunding.common.dto.RewardDTO;
import ypfunding.common.dto.RewardStatusDTO;
import ypfunding.common.protocol.packets.request.RequestRewardListPacket;
import ypfunding.common.protocol.packets.response.ResponseRewardListPacket;
import ypfunding.server.bootstrap.AppContext;

import java.util.List;

// 리워드 목록 핸들러 [REQUEST 0x0A → RESPONSE 0x06]
// 리워드 목록은 RewardService(접근 권한 확인 포함)로 받고, 남은 수량은 FundService로 붙인다
public class RewardListPacketHandler implements RequestHandler<RequestRewardListPacket> {

    @Override
    public void handle(RequestEvent event, RequestRewardListPacket packet) {
        AppContext context = event.getServer().getAppContext();
        List<RewardDTO> rewards = context.getRewardService()
                .getRewardsByProject(event.getLoginUser(), packet.getProjectId());
        List<RewardStatusDTO> statuses = context.getFundService().getRewardStatuses(rewards);

        ResponseRewardListPacket response = new ResponseRewardListPacket();
        response.setRewards(statuses);
        event.reply(response);
    }
}
