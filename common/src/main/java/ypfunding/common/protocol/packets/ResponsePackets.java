package ypfunding.common.protocol.packets;

import lombok.Getter;
import ypfunding.common.protocol.packets.response.NotificationPacket;
import ypfunding.common.protocol.packets.response.ResponseImageChunkPacket;
import ypfunding.common.protocol.packets.response.ResponseAdminListPacket;
import ypfunding.common.protocol.packets.response.ResponseAllProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponseFundingStatusPacket;
import ypfunding.common.protocol.packets.response.ResponseLikeTogglePacket;
import ypfunding.common.protocol.packets.response.ResponseLoginPacket;
import ypfunding.common.protocol.packets.response.ResponseMyFundsPacket;
import ypfunding.common.protocol.packets.response.ResponseMyInfoPacket;
import ypfunding.common.protocol.packets.response.ResponseMyProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponsePendingProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectDetailPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectFilterPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectFundersPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectListPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectSearchPacket;
import ypfunding.common.protocol.packets.response.ResponseReviewListPacket;
import ypfunding.common.protocol.packets.response.ResponseRewardListPacket;
import ypfunding.common.protocol.packets.response.ResponseSupportStatusPacket;

//RESPONSE 패킷 등록표, 선언 순서 = 헤더 CODE
@Getter
public enum ResponsePackets implements Packets{
    // ===== 공통 – 계정 =====
    LOGIN(ResponseLoginPacket.class),                       // 0x00 로그인
    MY_INFO(ResponseMyInfoPacket.class),                    // 0x01 내 정보 조회

    // ===== 공통 – 프로젝트 조회 =====
    PROJECT_LIST(ResponseProjectListPacket.class),          // 0x02 프로젝트 목록
    PROJECT_SEARCH(ResponseProjectSearchPacket.class),      // 0x03 프로젝트명 검색
    PROJECT_FILTER(ResponseProjectFilterPacket.class),      // 0x04 카테고리·진행 상태 조회
    PROJECT_DETAIL(ResponseProjectDetailPacket.class),      // 0x05 프로젝트 상세
    REWARD_LIST(ResponseRewardListPacket.class),            // 0x06 리워드 목록
    REVIEW_LIST(ResponseReviewListPacket.class),            // 0x07 프로젝트 리뷰 목록

    // ===== 서포터 =====
    MY_FUNDS(ResponseMyFundsPacket.class),                  // 0x08 내 후원 내역
    LIKE_TOGGLE(ResponseLikeTogglePacket.class),            // 0x09 좋아요 토글

    // ===== 메이커 =====
    MY_PROJECTS(ResponseMyProjectsPacket.class),            // 0x0A 내 프로젝트 목록·검색
    FUNDING_STATUS(ResponseFundingStatusPacket.class),      // 0x0B 펀딩 현황
    PROJECT_FUNDERS(ResponseProjectFundersPacket.class),    // 0x0C 프로젝트별 후원자 목록

    // ===== 관리자 =====
    PENDING_PROJECTS(ResponsePendingProjectsPacket.class),  // 0x0D 승인 대기 목록·검색
    ALL_PROJECTS(ResponseAllProjectsPacket.class),          // 0x0E 전체 프로젝트 현황
    SUPPORT_STATUS(ResponseSupportStatusPacket.class),      // 0x0F 프로젝트 후원 현황
    ADMIN_LIST(ResponseAdminListPacket.class),              // 0x10 관리자 목록

    // ===== 서버 알림 (요청과 무관) =====
    NOTIFICATION(NotificationPacket.class),                 // 0x11 서버 알림

    // ===== 이미지 (분할 전송) =====
    IMAGE_DOWNLOAD(ResponseImageChunkPacket.class),         // 0x12 리워드 이미지 다운로드 조각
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
