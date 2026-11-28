package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestSignupPacket;

// 회원가입 핸들러 [REQUEST 0x01 → RESULT]
public class SignupPacketHandler implements RequestHandler<RequestSignupPacket> {

    @Override
    public void handle(RequestEvent event, RequestSignupPacket packet) {
        event.getServer().getAppContext().getAuthService()
                .signup(packet.getLoginId(), packet.getPassword(), packet.getName(), packet.getAddress());
        event.success();
    }
}