package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestProfileUpdatePacket;

// 개인 정보 수정 핸들러 [REQUEST 0x03 → RESULT]
public class ProfileUpdatePacketHandler implements RequestHandler<RequestProfileUpdatePacket> {

    @Override
    public void handle(RequestEvent event, RequestProfileUpdatePacket packet) {
        event.getServer().getAppContext().getUserService()
                .updateProfile(event.getLoginUser(), packet.getName(), packet.getAddress());
        event.success();
    }
}