package ypfunding.server.network;

import ypfunding.common.dto.FundingStatusDTO;
import ypfunding.common.protocol.packets.request.RequestFundingStatusPacket;
import ypfunding.common.protocol.packets.response.ResponseFundingStatusPacket;

// 펀딩 현황 핸들러 [REQUEST 0x12 → RESPONSE 0x09]
public class FundingStatusPacketHandler implements RequestHandler<RequestFundingStatusPacket> {

    @Override
    public void handle(RequestEvent event, RequestFundingStatusPacket packet) {
        FundingStatusDTO status = event.getServer().getAppContext().getFundingStatusService()
                .getFundingStatus(event.getLoginUser(), packet.getProjectId());
        ResponseFundingStatusPacket response = new ResponseFundingStatusPacket();
        response.setFundingStatus(status);
        event.reply(response);
    }
}