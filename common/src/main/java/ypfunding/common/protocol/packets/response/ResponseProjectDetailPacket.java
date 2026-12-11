package ypfunding.common.protocol.packets.response;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.dto.ProjectDTO;
import ypfunding.common.dto.ProjectDetailDTO;
import ypfunding.common.dto.RejectDTO;
import ypfunding.common.dto.ReviewDTO;
import ypfunding.common.dto.RewardDTO;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.ResponsePacket;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.common.type.Category;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 프로젝트 상세 응답 [RESPONSE 0x04]
@Getter
@Setter
public class ResponseProjectDetailPacket implements ResponsePacket {

    private ProjectDetailDTO detail;

    @Override
    public void encode(ByteBuffer out) {
        // 1. 프로젝트 기본 정보
        ProjectDTO projectDTO = detail.getProject();
        out.putLong(projectDTO.getProjectId());
        out.putLong(projectDTO.getUserId());
        PacketIO.putString(out, projectDTO.getTitle());
        PacketIO.putString(out, projectDTO.getDescription());
        PacketIO.putEnum(out, projectDTO.getCategoryName());
        out.putLong(projectDTO.getGoal());
        out.putInt(projectDTO.getDuration());
        PacketIO.putString(out, projectDTO.getStartDate() == null ? null : projectDTO.getStartDate().toString());
        PacketIO.putString(out, projectDTO.getEndDate() == null ? null : projectDTO.getEndDate().toString());
        PacketIO.putEnum(out, projectDTO.getApprovalStatus());

        // 2. 리워드 목록
        List<RewardDTO> rewards = detail.getRewards() == null ? List.of() : detail.getRewards();
        out.putInt(rewards.size());
        for (RewardDTO rewardDTO : rewards) {
            out.putLong(rewardDTO.getRewardId());
            out.putLong(rewardDTO.getProjectId());
            PacketIO.putString(out, rewardDTO.getName());
            out.putLong(rewardDTO.getPrice());
            PacketIO.putString(out, rewardDTO.getDescription());
            out.putLong(rewardDTO.getStock() == null ? 0L : rewardDTO.getStock());
        }

        // 3. 대표 이미지가 있는 리워드 ID 목록
        List<Long> imgIds = detail.getRewardIdsWithImage() == null ? List.of() : detail.getRewardIdsWithImage();
        out.putInt(imgIds.size());
        for (Long id : imgIds) {
            out.putLong(id);
        }

        // 4. 리뷰 목록 (최신순)
        List<ReviewDTO> reviews = detail.getReviews() == null ? List.of() : detail.getReviews();
        out.putInt(reviews.size());
        for (ReviewDTO reviewDTO : reviews) {
            out.putLong(reviewDTO.getFundId());
            out.putInt(reviewDTO.getStar());
            PacketIO.putString(out, reviewDTO.getContent());
            PacketIO.putString(out, reviewDTO.getDate() == null ? null : reviewDTO.getDate().toString());
            PacketIO.putString(out, reviewDTO.getRewardName());
        }

        // 5. 최근 거절 사유 (있을 때만)
        RejectDTO rejectDTO = detail.getLatestRejectReason();
        PacketIO.putBoolean(out, rejectDTO != null);
        if (rejectDTO != null) {
            out.putLong(rejectDTO.getRejectReasonId());
            out.putLong(rejectDTO.getProjectId());
            PacketIO.putString(out, rejectDTO.getReason());
            PacketIO.putString(out, rejectDTO.getCreatedAt() == null ? null : rejectDTO.getCreatedAt().toString());
        }

        // 6. 좋아요 수, 내가 눌렀는지
        out.putInt(detail.getLikeCount());
        PacketIO.putBoolean(out, detail.isLiked());
    }

    @Override
    public void decode(ByteBuffer in) {
        detail = new ProjectDetailDTO();

        // 1. 프로젝트 기본 정보
        ProjectDTO projectDTO = new ProjectDTO();
        projectDTO.setProjectId(in.getLong());
        projectDTO.setUserId(in.getLong());
        projectDTO.setTitle(PacketIO.getString(in));
        projectDTO.setDescription(PacketIO.getString(in));
        projectDTO.setCategoryName(PacketIO.getEnum(in, Category.class));
        projectDTO.setGoal(in.getLong());
        projectDTO.setDuration(in.getInt());
        String startRaw = PacketIO.getString(in);
        projectDTO.setStartDate(startRaw == null ? null : LocalDateTime.parse(startRaw));
        String endRaw = PacketIO.getString(in);
        projectDTO.setEndDate(endRaw == null ? null : LocalDateTime.parse(endRaw));
        projectDTO.setApprovalStatus(PacketIO.getEnum(in, ApprovalStatus.class));
        detail.setProject(projectDTO);

        // 2. 리워드 목록
        int rewardCount = in.getInt();
        List<RewardDTO> rewards = new ArrayList<>(rewardCount);
        for (int i = 0; i < rewardCount; i++) {
            RewardDTO rewardDTO = new RewardDTO();
            rewardDTO.setRewardId(in.getLong());
            rewardDTO.setProjectId(in.getLong());
            rewardDTO.setName(PacketIO.getString(in));
            rewardDTO.setPrice(in.getLong());
            rewardDTO.setDescription(PacketIO.getString(in));
            rewardDTO.setStock(in.getLong());
            rewards.add(rewardDTO);
        }
        detail.setRewards(rewards);

        // 3. 대표 이미지가 있는 리워드 ID 목록
        int imgCount = in.getInt();
        List<Long> imgIds = new ArrayList<>(imgCount);
        for (int i = 0; i < imgCount; i++) {
            imgIds.add(in.getLong());
        }
        detail.setRewardIdsWithImage(imgIds);

        // 4. 리뷰 목록
        int reviewCount = in.getInt();
        List<ReviewDTO> reviews = new ArrayList<>(reviewCount);
        for (int i = 0; i < reviewCount; i++) {
            ReviewDTO reviewDTO = new ReviewDTO();
            reviewDTO.setFundId(in.getLong());
            reviewDTO.setStar(in.getInt());
            reviewDTO.setContent(PacketIO.getString(in));
            String dateRaw = PacketIO.getString(in);
            reviewDTO.setDate(dateRaw == null ? null : LocalDateTime.parse(dateRaw));
            reviewDTO.setRewardName(PacketIO.getString(in));
            reviews.add(reviewDTO);
        }
        detail.setReviews(reviews);

        // 5. 최근 거절 사유
        if (PacketIO.getBoolean(in)) {
            RejectDTO rejectDTO = new RejectDTO();
            rejectDTO.setRejectReasonId(in.getLong());
            rejectDTO.setProjectId(in.getLong());
            rejectDTO.setReason(PacketIO.getString(in));
            String createdRaw = PacketIO.getString(in);
            rejectDTO.setCreatedAt(createdRaw == null ? null : LocalDateTime.parse(createdRaw));
            detail.setLatestRejectReason(rejectDTO);
        }

        // 6. 좋아요 수, 내가 눌렀는지
        detail.setLikeCount(in.getInt());
        detail.setLiked(PacketIO.getBoolean(in));
    }
}