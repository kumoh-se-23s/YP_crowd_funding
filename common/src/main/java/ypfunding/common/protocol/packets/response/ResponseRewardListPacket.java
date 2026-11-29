package ypfunding.common.protocol.packets.response;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.dto.RewardStatusDTO;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.ResponsePacket;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

// 리워드 목록 응답 [RESPONSE 0x06]
// 후원 신청 화면과 동시성 시연에서 남은 수량을 보여줘야 해서 RewardDTO 대신 RewardStatusDTO(남은 수량 포함)를 담는다
@Getter
@Setter
public class ResponseRewardListPacket implements ResponsePacket {

    private List<RewardStatusDTO> rewards = new ArrayList<>();

    @Override
    public void encode(ByteBuffer out) {
        out.putInt(rewards.size());
        for (RewardStatusDTO r : rewards) {
            out.putLong(r.getRewardId());
            PacketIO.putString(out, r.getName());
            out.putLong(r.getPrice() == null ? 0L : r.getPrice());
            out.putLong(r.getStock() == null ? 0L : r.getStock());
            out.putLong(r.getAppliedQuantity() == null ? 0L : r.getAppliedQuantity());
            PacketIO.putBoolean(out, r.getRemainingQuantity() != null);     // 무제한이면 남은 수량 없음
            if (r.getRemainingQuantity() != null) {
                out.putLong(r.getRemainingQuantity());
            }
            PacketIO.putBoolean(out, r.isUnlimited());
        }
    }

    @Override
    public void decode(ByteBuffer in) {
        int n = in.getInt();
        rewards = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            RewardStatusDTO r = new RewardStatusDTO();
            r.setRewardId(in.getLong());
            r.setName(PacketIO.getString(in));
            r.setPrice(in.getLong());
            r.setStock(in.getLong());
            r.setAppliedQuantity(in.getLong());
            if (PacketIO.getBoolean(in)) {
                r.setRemainingQuantity(in.getLong());
            }
            r.setUnlimited(PacketIO.getBoolean(in));
            rewards.add(r);
        }
    }
}
