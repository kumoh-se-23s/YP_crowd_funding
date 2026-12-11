package ypfunding.common.protocol.packets.response;

import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.common.type.Category;
import ypfunding.common.type.ProjectFundingStatus;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 서포터 프로젝트 목록 응답(목록·이름 검색·카테고리 조회) 3개가 같은 형식으로 쓰고 읽도록 묶은 도우미.
 * 필드 순서는 ResponseAllProjectsPacket과 같고, 마지막에 좋아요 수를 더 보낸다. 날짜는 LocalDateTime 문자열.
 */
final class ProjectQueryListCodec {

    private ProjectQueryListCodec() {
    }

    static void encode(ByteBuffer out, List<ProjectQueryDTO> projects) {
        List<ProjectQueryDTO> list = projects == null ? List.of() : projects;
        out.putInt(list.size());
        for (ProjectQueryDTO p : list) {
            out.putLong(p.getProjectId());
            out.putLong(p.getUserId());
            PacketIO.putString(out, p.getTitle());
            out.putLong(p.getGoal() == null ? 0L : p.getGoal());
            out.putInt(p.getDuration() == null ? 0 : p.getDuration());
            PacketIO.putString(out, p.getStartDate() == null ? null : p.getStartDate().toString());
            PacketIO.putString(out, p.getEndDate() == null ? null : p.getEndDate().toString());
            PacketIO.putEnum(out, p.getApprovalStatus());
            PacketIO.putEnum(out, p.getCategoryName());
            out.putLong(p.getSupporterCount() == null ? 0L : p.getSupporterCount());
            out.putLong(p.getSoldPrice() == null ? 0L : p.getSoldPrice());
            out.putDouble(p.getFundProgress() == null ? 0.0 : p.getFundProgress());
            PacketIO.putEnum(out, p.getProjectFundingStatus());
            out.putLong(p.getLikeCount() == null ? 0L : p.getLikeCount());
        }
    }

    static List<ProjectQueryDTO> decode(ByteBuffer in) {
        int n = in.getInt();
        List<ProjectQueryDTO> projects = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ProjectQueryDTO p = new ProjectQueryDTO();
            p.setProjectId(in.getLong());
            p.setUserId(in.getLong());
            p.setTitle(PacketIO.getString(in));
            p.setGoal(in.getLong());
            p.setDuration(in.getInt());
            String startRaw = PacketIO.getString(in);
            p.setStartDate(startRaw == null ? null : LocalDateTime.parse(startRaw));
            String endRaw = PacketIO.getString(in);
            p.setEndDate(endRaw == null ? null : LocalDateTime.parse(endRaw));
            p.setApprovalStatus(PacketIO.getEnum(in, ApprovalStatus.class));
            p.setCategoryName(PacketIO.getEnum(in, Category.class));
            p.setSupporterCount(in.getLong());
            p.setSoldPrice(in.getLong());
            p.setFundProgress(in.getDouble());
            p.setProjectFundingStatus(PacketIO.getEnum(in, ProjectFundingStatus.class));
            p.setLikeCount(in.getLong());
            projects.add(p);
        }
        return projects;
    }
}
