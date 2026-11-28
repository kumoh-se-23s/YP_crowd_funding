package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.common.type.ProjectFundingStatus;

import java.nio.ByteBuffer;

// 내 프로젝트 목록·검색 요청 [REQUEST 0x15]
@Getter
@Setter
public class RequestMyProjectsPacket implements RequestPacket {

    private String projectName;                    // null/빈값이면 전체
    private ApprovalStatus approvalStatus;         // null이면 전체
    private ProjectFundingStatus fundingStatus;    // null이면 전체

    @Override
    public void encode(ByteBuffer out) {
        PacketIO.putString(out, projectName);
        PacketIO.putEnum(out, approvalStatus);
        PacketIO.putEnum(out, fundingStatus);
    }

    @Override
    public void decode(ByteBuffer in) {
        projectName = PacketIO.getString(in);
        approvalStatus = PacketIO.getEnum(in, ApprovalStatus.class);
        fundingStatus = PacketIO.getEnum(in, ProjectFundingStatus.class);
    }
}