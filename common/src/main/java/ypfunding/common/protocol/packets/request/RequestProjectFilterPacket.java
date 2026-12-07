package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;
import ypfunding.common.type.Category;
import ypfunding.common.type.SupporterSortType;

import java.nio.ByteBuffer;

// 카테고리·진행 상태 조회 요청 [REQUEST 0x08]
@Getter
@Setter
public class RequestProjectFilterPacket implements RequestPacket {

    private Category category;                          // null이면 전체 카테고리
    private Boolean ongoing;                            // true = 진행 중, false = 마감, null = 전체
    private SupporterSortType sortType = SupporterSortType.LATEST;
    private boolean ascending;                          // 최신순이면 무시

    @Override
    public void encode(ByteBuffer out) {
        PacketIO.putEnum(out, category);
        out.put(ongoing == null ? (byte) 2 : (ongoing ? (byte) 1 : (byte) 0)); // 0 마감, 1 진행 중, 2 전체
        PacketIO.putEnum(out, sortType);
        PacketIO.putBoolean(out, ascending);
    }

    @Override
    public void decode(ByteBuffer in) {
        category = PacketIO.getEnum(in, Category.class);
        byte progress = in.get();
        ongoing = progress == 2 ? null : progress == 1;
        sortType = PacketIO.getEnum(in, SupporterSortType.class);
        ascending = PacketIO.getBoolean(in);
    }
}
