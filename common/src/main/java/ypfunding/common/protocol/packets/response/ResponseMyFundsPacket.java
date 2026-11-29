package ypfunding.common.protocol.packets.response;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.dto.FundQueryDTO;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.ResponsePacket;
import ypfunding.common.type.ProjectFundingStatus;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 내 후원 내역 응답 [RESPONSE 0x08]
// fundId(유효한 후원만)와 canceledFundId(취소만)는 null일 수 있어 값 유무를 먼저 쓴다
@Getter
@Setter
public class ResponseMyFundsPacket implements ResponsePacket {

    private List<FundQueryDTO> funds = new ArrayList<>();

    @Override
    public void encode(ByteBuffer out) {
        out.putInt(funds.size());
        for (FundQueryDTO f : funds) {
            putNullableLong(out, f.getFundId());
            putNullableLong(out, f.getCanceledFundId());
            out.putLong(f.getProjectId() == null ? 0L : f.getProjectId());
            PacketIO.putString(out, f.getProjectTitle());
            PacketIO.putString(out, f.getRewardName());
            out.putLong(f.getQuantity() == null ? 0L : f.getQuantity());
            out.putLong(f.getAmount() == null ? 0L : f.getAmount());
            PacketIO.putString(out, f.getDate() == null ? null : f.getDate().toString());
            PacketIO.putBoolean(out, f.isCanceled());
            PacketIO.putEnum(out, f.getStatus());
            PacketIO.putString(out, f.getCancelReason());
            PacketIO.putBoolean(out, f.isReviewed());
        }
    }

    @Override
    public void decode(ByteBuffer in) {
        int n = in.getInt();
        funds = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            FundQueryDTO f = new FundQueryDTO();
            f.setFundId(getNullableLong(in));
            f.setCanceledFundId(getNullableLong(in));
            f.setProjectId(in.getLong());
            f.setProjectTitle(PacketIO.getString(in));
            f.setRewardName(PacketIO.getString(in));
            f.setQuantity(in.getLong());
            f.setAmount(in.getLong());
            String dateRaw = PacketIO.getString(in);
            f.setDate(dateRaw == null ? null : LocalDateTime.parse(dateRaw));
            f.setCanceled(PacketIO.getBoolean(in));
            f.setStatus(PacketIO.getEnum(in, ProjectFundingStatus.class));
            f.setCancelReason(PacketIO.getString(in));
            f.setReviewed(PacketIO.getBoolean(in));
            funds.add(f);
        }
    }

    private static void putNullableLong(ByteBuffer out, Long value) {
        PacketIO.putBoolean(out, value != null);
        if (value != null) {
            out.putLong(value);
        }
    }

    private static Long getNullableLong(ByteBuffer in) {
        return PacketIO.getBoolean(in) ? in.getLong() : null;
    }
}
