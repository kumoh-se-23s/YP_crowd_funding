package ypfunding.server.network;

import ypfunding.common.protocol.packets.request.RequestImageChunkPacket;

// 리워드 이미지 업로드 조각 핸들러 [REQUEST 0x1E → 응답 없음]
public class ImageUploadPacketHandler implements RequestHandler<RequestImageChunkPacket> {
    @Override
    public void handle(RequestEvent event, RequestImageChunkPacket packet) {
        // 조각마다 응답하면 클라이언트의 요청-응답 짝이 어긋나니 응답 x
        event.getImageUploads().receive(packet);
    }
}
