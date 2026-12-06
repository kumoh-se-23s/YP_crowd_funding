package ypfunding.common.protocol;

import ypfunding.common.constant.DomainRules;
import ypfunding.common.dto.ImageDTO;
import ypfunding.common.protocol.packets.SequentialPacket;
import ypfunding.common.protocol.packets.SequentialPacketResolver;
import ypfunding.common.protocol.packets.request.RequestImageChunkPacket;
import ypfunding.common.protocol.packets.response.ResponseImageChunkPacket;
import ypfunding.common.util.FileUtil;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;

// 이미지 분할 전송 도우미 (업로드·다운로드 공통)
// 조각으로 나눠 보내는 내용 = 파일명(문자열) + 이미지 길이(int 4) + 이미지 바이트
public final class ImageTransfer {
    private ImageTransfer() {
    }

    // 복원 데이터 최대 크기 = 파일명(길이 4 + 최대 255자 × UTF-8 4바이트) + 이미지 길이 4 + 이미지 최대 5MB
    public static final int MAX_PAYLOAD_BYTES =
            4 + DomainRules.MAX_IMAGE_NAME_LENGTH * 4 + 4 + DomainRules.MAX_IMAGE_BYTES;

    public static List<RequestImageChunkPacket> toRequestChunks(int id, ImageDTO image) {
        return SequentialPacket.split(id, pack(image), RequestImageChunkPacket::new);
    }

    public static List<ResponseImageChunkPacket> toResponseChunks(int id, ImageDTO image) {
        return SequentialPacket.split(id, pack(image), ResponseImageChunkPacket::new);
    }

    public static SequentialPacketResolver newResolver() {
        return new SequentialPacketResolver(MAX_PAYLOAD_BYTES);
    }

    // 복원된 바이트 → ImageDTO (형식은 바이트 내용으로 판별)
    public static ImageDTO unpack(byte[] payload) {
        ByteBuffer in = ByteBuffer.wrap(payload);
        String name = PacketIO.getString(in);
        int len = in.getInt();
        if (len < 0 || len != in.remaining()) {
            throw new IllegalArgumentException("잘못된 이미지 길이: " + len);
        }
        byte[] data = new byte[len];
        in.get(data);

        ImageDTO image = new ImageDTO();
        image.setName(name);
        image.setImageData(data);
        image.setType(FileUtil.detectImageMimeType(data));
        return image;
    }

    private static byte[] pack(ImageDTO image) {
        byte[] data = image.getImageData();
        String name = image.getName();
        int nameBytes = name == null ? 0 : name.getBytes(StandardCharsets.UTF_8).length;
        ByteBuffer out = ByteBuffer.allocate(4 + nameBytes + 4 + data.length);
        PacketIO.putString(out, name);
        out.putInt(data.length);
        out.put(data);
        return out.array();
    }
}
