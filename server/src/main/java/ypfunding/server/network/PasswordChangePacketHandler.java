package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestPasswordChangePacket;

// 비밀번호 변경 핸들러 [REQUEST 0x05 → RESULT]
public class PasswordChangePacketHandler implements RequestHandler<RequestPasswordChangePacket> {

    @Override
    public void handle(RequestEvent event, RequestPasswordChangePacket packet) {
        event.getServer().getAppContext().getAuthService()
                .changePassword(event.getLoginUser(), packet.getCurrentPassword(), packet.getNewPassword());
        event.success();
    }
}