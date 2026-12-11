package ypfunding.common.protocol.packets.response;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.protocol.packets.ResponsePacket;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

// 카테고리·진행 상태 조회 응답 [RESPONSE 0x03]
@Getter
@Setter
public class ResponseProjectFilterPacket implements ResponsePacket {

    private List<ProjectQueryDTO> projects = new ArrayList<>();

    @Override
    public void encode(ByteBuffer out) {
        ProjectQueryListCodec.encode(out, projects);
    }

    @Override
    public void decode(ByteBuffer in) {
        projects = ProjectQueryListCodec.decode(in);
    }
}
