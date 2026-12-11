package ypfunding.server.network;

import ypfunding.common.dto.FundQueryDTO;
import ypfunding.common.protocol.packets.request.RequestMyFundsPacket;
import ypfunding.common.protocol.packets.response.ResponseMyFundsPacket;

import java.util.List;

// 내 후원 내역 핸들러 [REQUEST 0x0C → RESPONSE 0x06]
public class MyFundsPacketHandler implements RequestHandler<RequestMyFundsPacket> {

    @Override
    public void handle(RequestEvent event, RequestMyFundsPacket packet) {
        List<FundQueryDTO> funds = event.getServer().getAppContext().getFundService()
                .getMyFunds(event.getLoginUser());

        ResponseMyFundsPacket response = new ResponseMyFundsPacket();
        response.setFunds(funds);
        event.reply(response);
    }
}
