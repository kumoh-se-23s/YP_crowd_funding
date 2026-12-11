package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;
import ypfunding.common.type.SupporterSortType;

import java.nio.ByteBuffer;

// 프로젝트명 검색 요청 [REQUEST 0x06]
@Getter
@Setter
public class RequestProjectSearchPacket implements RequestPacket {

    private String projectName;                         // null/빈값이면 진행 중 전체
    private SupporterSortType sortType = SupporterSortType.LATEST;
    private boolean ascending;                          // 최신순이면 무시

    @Override
    public void encode(ByteBuffer out) {
        PacketIO.putString(out, projectName);
        PacketIO.putEnum(out, sortType);
        PacketIO.putBoolean(out, ascending);
    }

    @Override
    public void decode(ByteBuffer in) {
        projectName = PacketIO.getString(in);
        sortType = PacketIO.getEnum(in, SupporterSortType.class);
        ascending = PacketIO.getBoolean(in);
    }
}
