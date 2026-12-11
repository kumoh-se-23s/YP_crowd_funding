package ypfunding.common.protocol.packets;

import lombok.Getter;
import ypfunding.common.protocol.packets.response.ResponseImageChunkPacket;
import ypfunding.common.protocol.packets.response.ResponseAllProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponseFundingStatusPacket;
import ypfunding.common.protocol.packets.response.ResponseLikeTogglePacket;
import ypfunding.common.protocol.packets.response.ResponseLoginPacket;
import ypfunding.common.protocol.packets.response.ResponseMyFundsPacket;
import ypfunding.common.protocol.packets.response.ResponseMyProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponsePendingProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectDetailPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectFilterPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectListPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectSearchPacket;
import ypfunding.common.protocol.packets.response.ResponseRewardListPacket;

//RESPONSE 패킷 등록표, 선언 순서 = 헤더 CODE
@Getter
public enum ResponsePackets implements Packets{
    // ===== 공통 – 계정 =====
    LOGIN(ResponseLoginPacket.class),                       // 0x00 로그인

    // ===== 공통 – 프로젝트 조회 =====
    PROJECT_LIST(ResponseProjectListPacket.class),          // 0x01 프로젝트 목록
    PROJECT_SEARCH(ResponseProjectSearchPacket.class),      // 0x02 프로젝트명 검색
    PROJECT_FILTER(ResponseProjectFilterPacket.class),      // 0x03 카테고리·진행 상태 조회
    PROJECT_DETAIL(ResponseProjectDetailPacket.class),      // 0x04 프로젝트 상세
    REWARD_LIST(ResponseRewardListPacket.class),            // 0x05 리워드 목록

    // ===== 서포터 =====
    MY_FUNDS(ResponseMyFundsPacket.class),                  // 0x06 내 후원 내역
    LIKE_TOGGLE(ResponseLikeTogglePacket.class),            // 0x07 좋아요 토글

    // ===== 메이커 =====
    MY_PROJECTS(ResponseMyProjectsPacket.class),            // 0x08 내 프로젝트 목록·검색
    FUNDING_STATUS(ResponseFundingStatusPacket.class),      // 0x09 펀딩 현황

    // ===== 관리자 =====
    PENDING_PROJECTS(ResponsePendingProjectsPacket.class),  // 0x0A 승인 대기 목록·검색
    ALL_PROJECTS(ResponseAllProjectsPacket.class),          // 0x0B 전체 프로젝트 현황

    // ===== 이미지 (분할 전송) =====
    IMAGE_DOWNLOAD(ResponseImageChunkPacket.class),         // 0x0C 리워드 이미지 다운로드 조각
    ;
    private final Class<? extends ResponsePacket> packetClass;

    ResponsePackets(Class<? extends ResponsePacket> packetClass) {
        this.packetClass = packetClass;
    }

    @Override
    public Class<? extends ResponsePacket> getPacketClass() {
        return packetClass;
    }
}
