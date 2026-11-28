package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.dto.ProjectDTO;
import ypfunding.common.dto.RewardDTO;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;
import ypfunding.common.type.Category;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
// 프로젝트 등록 신청 요청 [REQUEST 0x11]
public class RequestProjectCreatePacket implements RequestPacket {

    private ProjectDTO project;
    private List<RewardDTO> rewards = new ArrayList<>();

    @Override
    public void encode(ByteBuffer out) {
        // 프로젝트 기본 정보
        PacketIO.putString(out, project.getTitle());
        PacketIO.putString(out, project.getDescription());
        PacketIO.putEnum(out, project.getCategoryName());
        out.putLong(project.getGoal());
        out.putInt(project.getDuration());

        // 리워드 목록
        out.putInt(rewards.size());
        for (RewardDTO r : rewards) {
            PacketIO.putString(out, r.getName());
            out.putLong(r.getPrice());
            PacketIO.putString(out, r.getDescription());
            out.putLong(r.getStock());
        }
    }

    @Override
    public void decode(ByteBuffer in) {
        // 프로젝트 기본 정보
        project = new ProjectDTO();
        project.setTitle(PacketIO.getString(in));
        project.setDescription(PacketIO.getString(in));
        project.setCategoryName(PacketIO.getEnum(in, Category.class));
        project.setGoal(in.getLong());
        project.setDuration(in.getInt());

        // 리워드 목록
        int num = in.getInt();
        rewards = new ArrayList<>(num);
        for (int i = 0; i < num; i++) {
            RewardDTO rewardDTO = new RewardDTO();
            rewardDTO.setName(PacketIO.getString(in));
            rewardDTO.setPrice(in.getLong());
            rewardDTO.setDescription(PacketIO.getString(in));
            rewardDTO.setStock(in.getLong());
            rewards.add(rewardDTO);
        }
    }
}
