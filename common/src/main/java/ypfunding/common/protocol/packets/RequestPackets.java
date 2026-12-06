package ypfunding.common.protocol.packets;

import lombok.Getter;
import ypfunding.common.protocol.packets.request.MessagePacket;
import ypfunding.common.protocol.packets.request.RequestAdminListPacket;
import ypfunding.common.protocol.packets.request.RequestAllProjectsPacket;
import ypfunding.common.protocol.packets.request.RequestFundCancelPacket;
import ypfunding.common.protocol.packets.request.RequestFundPacket;
import ypfunding.common.protocol.packets.request.RequestFundingStatusPacket;
import ypfunding.common.protocol.packets.request.RequestImageChunkPacket;
import ypfunding.common.protocol.packets.request.RequestLikeTogglePacket;
import ypfunding.common.protocol.packets.request.RequestLoginPacket;
import ypfunding.common.protocol.packets.request.RequestLogoutPacket;
import ypfunding.common.protocol.packets.request.RequestMyFundsPacket;
import ypfunding.common.protocol.packets.request.RequestMyInfoPacket;
import ypfunding.common.protocol.packets.request.RequestMyProjectsPacket;
import ypfunding.common.protocol.packets.request.RequestPasswordChangePacket;
import ypfunding.common.protocol.packets.request.RequestPendingProjectsPacket;
import ypfunding.common.protocol.packets.request.RequestProfileUpdatePacket;
import ypfunding.common.protocol.packets.request.RequestProjectApprovePacket;
import ypfunding.common.protocol.packets.request.RequestProjectCreatePacket;
import ypfunding.common.protocol.packets.request.RequestProjectDetailPacket;
import ypfunding.common.protocol.packets.request.RequestProjectFilterPacket;
import ypfunding.common.protocol.packets.request.RequestProjectFundersPacket;
import ypfunding.common.protocol.packets.request.RequestProjectListPacket;
import ypfunding.common.protocol.packets.request.RequestProjectRejectPacket;
import ypfunding.common.protocol.packets.request.RequestProjectResubmitPacket;
import ypfunding.common.protocol.packets.request.RequestProjectSearchPacket;
import ypfunding.common.protocol.packets.request.RequestReviewListPacket;
import ypfunding.common.protocol.packets.request.RequestReviewWritePacket;
import ypfunding.common.protocol.packets.request.RequestRewardCreatePacket;
import ypfunding.common.protocol.packets.request.RequestRewardImagePacket;
import ypfunding.common.protocol.packets.request.RequestRewardListPacket;
import ypfunding.common.protocol.packets.request.RequestRewardUpdatePacket;
import ypfunding.common.protocol.packets.request.RequestSignupPacket;
import ypfunding.common.protocol.packets.request.RequestSupportStatusPacket;

//REQUEST 패킷 등록표, 선언 순서 = CODE
@Getter
public enum RequestPackets implements Packets{
    // ===== 공통 – 계정 =====
    LOGIN(RequestLoginPacket.class),                        // 0x00 로그인
    SIGNUP(RequestSignupPacket.class),                      // 0x01 회원가입
    LOGOUT(RequestLogoutPacket.class),                      // 0x02 로그아웃
    MY_INFO(RequestMyInfoPacket.class),                     // 0x03 내 정보 조회
    PROFILE_UPDATE(RequestProfileUpdatePacket.class),       // 0x04 개인 정보 수정
    PASSWORD_CHANGE(RequestPasswordChangePacket.class),     // 0x05 비밀번호 변경

    // ===== 공통 – 프로젝트 조회 =====
    PROJECT_LIST(RequestProjectListPacket.class),           // 0x06 프로젝트 목록
    PROJECT_SEARCH(RequestProjectSearchPacket.class),       // 0x07 프로젝트명 검색
    PROJECT_FILTER(RequestProjectFilterPacket.class),       // 0x08 카테고리·진행 상태 조회
    PROJECT_DETAIL(RequestProjectDetailPacket.class),       // 0x09 프로젝트 상세
    REWARD_LIST(RequestRewardListPacket.class),             // 0x0A 리워드 목록
    REVIEW_LIST(RequestReviewListPacket.class),             // 0x0B 프로젝트 리뷰 목록

    // ===== 서포터 =====
    FUND(RequestFundPacket.class),                          // 0x0C 후원 신청
    FUND_CANCEL(RequestFundCancelPacket.class),             // 0x0D 후원 취소
    MY_FUNDS(RequestMyFundsPacket.class),                   // 0x0E 내 후원 내역
    REVIEW_WRITE(RequestReviewWritePacket.class),           // 0x0F 리뷰·별점 작성
    LIKE_TOGGLE(RequestLikeTogglePacket.class),             // 0x10 좋아요 토글

    // ===== 메이커 =====
    PROJECT_CREATE(RequestProjectCreatePacket.class),       // 0x11 프로젝트 등록 신청
    PROJECT_RESUBMIT(RequestProjectResubmitPacket.class),   // 0x12 반려 프로젝트 재신청
    REWARD_CREATE(RequestRewardCreatePacket.class),         // 0x13 리워드 추가
    REWARD_UPDATE(RequestRewardUpdatePacket.class),         // 0x14 리워드 수정
    MY_PROJECTS(RequestMyProjectsPacket.class),             // 0x15 내 프로젝트 목록·검색
    FUNDING_STATUS(RequestFundingStatusPacket.class),       // 0x16 펀딩 현황
    PROJECT_FUNDERS(RequestProjectFundersPacket.class),     // 0x17 프로젝트별 후원자 목록

    // ===== 관리자 =====
    PENDING_PROJECTS(RequestPendingProjectsPacket.class),   // 0x18 승인 대기 목록·검색
    PROJECT_APPROVE(RequestProjectApprovePacket.class),     // 0x19 프로젝트 승인
    PROJECT_REJECT(RequestProjectRejectPacket.class),       // 0x1A 프로젝트 거절(사유)
    ALL_PROJECTS(RequestAllProjectsPacket.class),           // 0x1B 전체 프로젝트 현황
    SUPPORT_STATUS(RequestSupportStatusPacket.class),       // 0x1C 프로젝트 후원 현황
    ADMIN_LIST(RequestAdminListPacket.class),               // 0x1D 관리자 목록

    // ===== 이미지 (분할 전송) =====
    IMAGE_UPLOAD(RequestImageChunkPacket.class),            // 0x1E 리워드 이미지 업로드 조각
    REWARD_IMAGE(RequestRewardImagePacket.class),           // 0x1F 리워드 이미지 다운로드

    // ===== 테스트 =====
    MESSAGE(MessagePacket.class),                           // 0x20 테스트 메시지
    ;
    private final Class<? extends RequestPacket> packetClass;

    RequestPackets(Class<? extends RequestPacket> packetClass) {
        this.packetClass = packetClass;
    }

    @Override
    public Class<? extends RequestPacket> getPacketClass() {
        return packetClass;
    }
}
