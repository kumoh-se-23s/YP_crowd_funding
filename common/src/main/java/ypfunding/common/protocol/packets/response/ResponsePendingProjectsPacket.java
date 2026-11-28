package ypfunding.common.protocol.packets.response;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.ResponsePacket;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.common.type.Category;
import ypfunding.common.type.ProjectFundingStatus;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 승인 대기 목록·검색 응답 [RESPONSE 0x0D]
@Getter
@Setter
public class ResponsePendingProjectsPacket implements ResponsePacket {

    private List<ProjectQueryDTO> projects = new ArrayList<>();

    @Override
    public void encode(ByteBuffer out) {
        out.putInt(projects.size());
        for (ProjectQueryDTO projectQueryDTO : projects) {
            out.putLong(projectQueryDTO.getProjectId());
            out.putLong(projectQueryDTO.getUserId());
            PacketIO.putString(out, projectQueryDTO.getTitle());
            out.putLong(projectQueryDTO.getGoal());
            out.putInt(projectQueryDTO.getDuration());
            PacketIO.putString(out, projectQueryDTO.getStartDate() == null ? null : projectQueryDTO.getStartDate().toString());
            PacketIO.putString(out, projectQueryDTO.getEndDate() == null ? null : projectQueryDTO.getEndDate().toString());
            PacketIO.putEnum(out, projectQueryDTO.getApprovalStatus());
            PacketIO.putEnum(out, projectQueryDTO.getCategoryName());
            out.putLong(projectQueryDTO.getSupporterCount() == null ? 0L : projectQueryDTO.getSupporterCount());
            out.putLong(projectQueryDTO.getSoldPrice() == null ? 0L : projectQueryDTO.getSoldPrice());
            out.putDouble(projectQueryDTO.getFundProgress() == null ? 0.0 : projectQueryDTO.getFundProgress());
            PacketIO.putEnum(out, projectQueryDTO.getProjectFundingStatus());
        }
    }

    @Override
    public void decode(ByteBuffer in) {
        int num = in.getInt();
        projects = new ArrayList<>(num);
        for (int i = 0; i < num; i++) {
            ProjectQueryDTO projectQueryDTO = new ProjectQueryDTO();
            projectQueryDTO.setProjectId(in.getLong());
            projectQueryDTO.setUserId(in.getLong());
            projectQueryDTO.setTitle(PacketIO.getString(in));
            projectQueryDTO.setGoal(in.getLong());
            projectQueryDTO.setDuration(in.getInt());
            String startRaw = PacketIO.getString(in);
            projectQueryDTO.setStartDate(startRaw == null ? null : LocalDateTime.parse(startRaw));
            String endRaw = PacketIO.getString(in);
            projectQueryDTO.setEndDate(endRaw == null ? null : LocalDateTime.parse(endRaw));
            projectQueryDTO.setApprovalStatus(PacketIO.getEnum(in, ApprovalStatus.class));
            projectQueryDTO.setCategoryName(PacketIO.getEnum(in, Category.class));
            projectQueryDTO.setSupporterCount(in.getLong());
            projectQueryDTO.setSoldPrice(in.getLong());
            projectQueryDTO.setFundProgress(in.getDouble());
            projectQueryDTO.setProjectFundingStatus(PacketIO.getEnum(in, ProjectFundingStatus.class));
            projects.add(projectQueryDTO);
        }
    }
}