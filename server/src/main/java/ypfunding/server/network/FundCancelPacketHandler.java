package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestFundCancelPacket;

// 후원 취소 핸들러 [REQUEST 0x0D → RESULT]
public class FundCancelPacketHandler implements RequestHandler<RequestFundCancelPacket> {

    @Override
    public void handle(RequestEvent event, RequestFundCancelPacket packet) {
        event.getServer().getAppContext().getFundService()
                .cancelFund(event.getLoginUser(), packet.getFundId(), packet.getContent());
        event.success();
        // 실패: 서비스가 BusinessException을 던지면 RESULT FAILED(사유) 자동 전송
    }
}
