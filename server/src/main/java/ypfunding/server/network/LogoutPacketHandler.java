package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestLogoutPacket;

// 로그아웃 핸들러 [REQUEST 0x02 → RESULT]
public class LogoutPacketHandler implements RequestHandler<RequestLogoutPacket> {

    @Override
    public void handle(RequestEvent event, RequestLogoutPacket packet) {
        event.logout();      // 연결은 유지, 로그인 정보만 해제
        event.success();
    }
}
