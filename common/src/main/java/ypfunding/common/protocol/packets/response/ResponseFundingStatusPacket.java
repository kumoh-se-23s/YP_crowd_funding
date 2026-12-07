package ypfunding.common.protocol.packets.response;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.dto.FundingStatusDTO;
import ypfunding.common.dto.FundingSupporterDTO;
import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.dto.RewardStatusDTO;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.ResponsePacket;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.common.type.ProjectFundingStatus;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 펀딩 현황 응답 [RESPONSE 0x0B]
@Getter
@Setter
public class ResponseFundingStatusPacket implements ResponsePacket {

    private FundingStatusDTO fundingStatus;

    @Override
    public void encode(ByteBuffer out) {
        // 1. 프로젝트 요약 정보
        ProjectQueryDTO projectQueryDTO = fundingStatus.getProject();
        out.putLong(projectQueryDTO.getProjectId());
        PacketIO.putString(out, projectQueryDTO.getTitle());
        out.putLong(projectQueryDTO.getGoal());
        PacketIO.putEnum(out, projectQueryDTO.getApprovalStatus());
        PacketIO.putEnum(out, projectQueryDTO.getProjectFundingStatus());
        out.putLong(projectQueryDTO.getSoldPrice() == null ? 0L : projectQueryDTO.getSoldPrice());
        out.putDouble(projectQueryDTO.getFundProgress() == null ? 0.0 : projectQueryDTO.getFundProgress());
        out.putLong(projectQueryDTO.getSupporterCount() == null ? 0L : projectQueryDTO.getSupporterCount());

        // 2. 리워드별 신청/남은 수량 목록
        List<RewardStatusDTO> rewards = fundingStatus.getRewards() == null
                ? List.of() : fundingStatus.getRewards();
        out.putInt(rewards.size());
        for (RewardStatusDTO rewardStatusDTO : rewards) {
            out.putLong(rewardStatusDTO.getRewardId());
            PacketIO.putString(out, rewardStatusDTO.getName());
            out.putLong(rewardStatusDTO.getPrice());
            out.putLong(rewardStatusDTO.getStock() == null ? 0L : rewardStatusDTO.getStock());
            out.putLong(rewardStatusDTO.getAppliedQuantity() == null ? 0L : rewardStatusDTO.getAppliedQuantity());
            out.putLong(rewardStatusDTO.getRemainingQuantity() == null ? 0L : rewardStatusDTO.getRemainingQuantity());
            PacketIO.putBoolean(out, rewardStatusDTO.isUnlimited());
        }

        // 3. 후원 서포터 및 배송지 목록
        List<FundingSupporterDTO> supporters = fundingStatus.getSupporters() == null
                ? List.of() : fundingStatus.getSupporters();
        out.putInt(supporters.size());
        for (FundingSupporterDTO supporterDTO : supporters) {
            out.putLong(supporterDTO.getFundId());
            PacketIO.putString(out, supporterDTO.getName());
            PacketIO.putString(out, supporterDTO.getAddress());
            out.putLong(supporterDTO.getRewardId());
            PacketIO.putString(out, supporterDTO.getRewardName());
            out.putLong(supporterDTO.getQuantity());
            out.putLong(supporterDTO.getAmount());
            PacketIO.putString(out, supporterDTO.getDate() == null ? null : supporterDTO.getDate().toString());
        }

        // 4. 개설자(메이커) 이름, 아이디
        PacketIO.putString(out, fundingStatus.getMakerName());
        PacketIO.putString(out, fundingStatus.getMakerLoginId());
    }

    @Override
    public void decode(ByteBuffer in) {
        fundingStatus = new FundingStatusDTO();

        // 1. 프로젝트 요약 정보
        ProjectQueryDTO projectQueryDTO = new ProjectQueryDTO();
        projectQueryDTO.setProjectId(in.getLong());
        projectQueryDTO.setTitle(PacketIO.getString(in));
        projectQueryDTO.setGoal(in.getLong());
        projectQueryDTO.setApprovalStatus(PacketIO.getEnum(in, ApprovalStatus.class));
        projectQueryDTO.setProjectFundingStatus(PacketIO.getEnum(in, ProjectFundingStatus.class));
        projectQueryDTO.setSoldPrice(in.getLong());
        projectQueryDTO.setFundProgress(in.getDouble());
        projectQueryDTO.setSupporterCount(in.getLong());
        fundingStatus.setProject(projectQueryDTO);

        // 2. 리워드별 신청/남은 수량 목록
        int rewardCount = in.getInt();
        List<RewardStatusDTO> rewards = new ArrayList<>(rewardCount);
        for (int i = 0; i < rewardCount; i++) {
            RewardStatusDTO rewardStatusDTO = new RewardStatusDTO();
            rewardStatusDTO.setRewardId(in.getLong());
            rewardStatusDTO.setName(PacketIO.getString(in));
            rewardStatusDTO.setPrice(in.getLong());
            rewardStatusDTO.setStock(in.getLong());
            rewardStatusDTO.setAppliedQuantity(in.getLong());
            long remain = in.getLong();
            boolean unlimited = PacketIO.getBoolean(in);
            rewardStatusDTO.setUnlimited(unlimited);
            rewardStatusDTO.setRemainingQuantity(unlimited ? null : remain);
            rewards.add(rewardStatusDTO);
        }
        fundingStatus.setRewards(rewards);

        // 3. 후원 서포터 및 배송지 목록
        int supporterCount = in.getInt();
        List<FundingSupporterDTO> supporters = new ArrayList<>(supporterCount);
        for (int i = 0; i < supporterCount; i++) {
            FundingSupporterDTO supporterDTO = new FundingSupporterDTO();
            supporterDTO.setFundId(in.getLong());
            supporterDTO.setName(PacketIO.getString(in));
            supporterDTO.setAddress(PacketIO.getString(in));
            supporterDTO.setRewardId(in.getLong());
            supporterDTO.setRewardName(PacketIO.getString(in));
            supporterDTO.setQuantity(in.getLong());
            supporterDTO.setAmount(in.getLong());
            String dateRaw = PacketIO.getString(in);
            supporterDTO.setDate(dateRaw == null ? null : LocalDateTime.parse(dateRaw));
            supporters.add(supporterDTO);
        }
        fundingStatus.setSupporters(supporters);

        // 4. 개설자(메이커) 이름, 아이디
        fundingStatus.setMakerName(PacketIO.getString(in));
        fundingStatus.setMakerLoginId(PacketIO.getString(in));
    }
}