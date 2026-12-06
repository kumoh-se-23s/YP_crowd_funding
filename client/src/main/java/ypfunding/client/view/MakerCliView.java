package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.session.ClientSession;
import ypfunding.client.util.ConsoleIO;
import ypfunding.common.constant.DomainRules;
import ypfunding.common.constant.NetworkConstants;
import ypfunding.common.dto.*;
import ypfunding.common.protocol.ImageTransfer;
import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.request.RequestFundingStatusPacket;
import ypfunding.common.protocol.packets.request.RequestImageChunkPacket;
import ypfunding.common.protocol.packets.request.RequestMyProjectsPacket;
import ypfunding.common.protocol.packets.request.RequestProjectCreatePacket;
import ypfunding.common.protocol.packets.request.RequestProjectDetailPacket;
import ypfunding.common.protocol.packets.request.RequestProjectResubmitPacket;
import ypfunding.common.protocol.packets.response.ResponseFundingStatusPacket;
import ypfunding.common.protocol.packets.response.ResponseMyProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectDetailPacket;
import ypfunding.common.protocol.packets.result.ResultFailedPacket;
import ypfunding.common.protocol.packets.result.ResultSuccessPacket;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.common.type.Category;
import ypfunding.common.util.DateTimeUtil;
import ypfunding.common.util.FileUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * - [1·2] 프로젝트 기본 정보 + 단일 카테고리 + 리워드(최소 2개) 및 대표 이미지 등록 신청 (0x11)
 * - [3] 반려된(REJECTED) 프로젝트 거절 사유 확인 및 수정·재신청 (0x12)
 * - [4] 프로젝트별 펀딩 현황 보기: 총 금액, 리워드별 신청/남은 수량, 서포터·배송지 (0x16)
 * - [5·14-상세] 프로젝트 상세 보기 및 최신순 리뷰 / 이미지 다운로드 연결 (ProjectDetailCliView)
 */
public class MakerCliView {

    private final ClientNetworkConnector connector;
    private final AuthCliView authCliView;
    private final ProjectDetailCliView projectDetailCliView;

    public MakerCliView(
            ClientNetworkConnector connector,
            AuthCliView authCliView,
            ProjectDetailCliView projectDetailCliView) {
        this.connector = connector;
        this.authCliView = authCliView;
        this.projectDetailCliView = projectDetailCliView;
    }

    /**
     * 메이커 메인 메뉴를 출력하고 선택한 기능을 수행
     */
    public void showMainMenu() {
        while (ClientSession.isLoggedIn()) {
            System.out.println();
            ConsoleIO.printDoubleLine();
            System.out.printf(" [메이커 메인 메뉴] 로그인: %s (%s)%n",
                    ClientSession.getUserDto().getName(),
                    ClientSession.getUserType().name());
            ConsoleIO.printDoubleLine();
            System.out.println(" 1. 프로젝트 등록 신청 (기본 정보 + 카테고리 1개 + 리워드/대표이미지)");
            System.out.println(" 2. 내 프로젝트 목록 및 관리 (상세 보기 / 펀딩 현황 / 반려 수정·재신청)");
            System.out.println(" 3. 개인정보 수정");
            System.out.println(" 0. 로그아웃");
            ConsoleIO.printSingleLine();

            int choice = ConsoleIO.readIntInRange("선택 > ", 0, 3);
            switch (choice) {
                case 1 -> handleRegisterProject();
                case 2 -> handleManageMyProjects();
                case 3 -> authCliView.showProfileUpdateMenu();
                case 0 -> {
                    authCliView.logout();
                    return;
                }
            }
        }
    }

    // =========================================================================
    // 1. 프로젝트 등록 신청 [REQUEST 0x11 -> RESULT]
    // =========================================================================

    private void handleRegisterProject() {
        System.out.println();
        System.out.println("---------------- [1. 프로젝트 기본 정보 등록] ----------------");
        ProjectDTO projectDTO = promptProjectBasicInfo();

        System.out.println();
        System.out.println("---------------- [2. 리워드 및 대표 이미지 등록 (최소 2개)] ----------------");
        List<RewardDTO> rewards = new ArrayList<>();
        Map<Integer, ImageDTO> rewardImagesByIndex = new HashMap<>();
        promptRewardsAndImages(rewards, rewardImagesByIndex);

        ConsoleIO.printSingleLine();
        if (!ConsoleIO.readYesNo("• 위 내용으로 프로젝트 등록을 신청하시겠습니까? (y/n) : ")) {
            System.out.println("=> [취소] 요청을 취소했습니다.");
            return;
        }

        RequestProjectCreatePacket request = new RequestProjectCreatePacket();
        request.setProject(projectDTO);
        request.setRewards(rewards);

        uploadRewardImages(rewardImagesByIndex);   // 이미지 조각을 먼저 보내고, 등록 요청은 그 뒤에
        sendResultRequest(request, "프로젝트 등록 신청이 완료되었습니다! (상태: PENDING)", timeoutFor(rewardImagesByIndex));
    }

    private ProjectDTO promptProjectBasicInfo() {
        String title = ConsoleIO.readNonBlankString("• 프로젝트 제목 (최대 " + DomainRules.MAX_PROJECT_TITLE_LENGTH + "자) : ");
        String description = ConsoleIO.readNonBlankString("• 프로젝트 설명 : ");
        Category category = ConsoleIO.selectSingleCategory();
        long goal = ConsoleIO.readLongMin("• 목표 금액 (원) : ", 1L);
        int duration = ConsoleIO.readIntInRange("• 펀딩 기간 (일) : ", 1, 3650);

        ProjectDTO dto = new ProjectDTO();
        dto.setTitle(title);
        dto.setDescription(description);
        dto.setCategoryName(category);
        dto.setGoal(goal);
        dto.setDuration(duration);
        return dto;
    }

    private void promptRewardsAndImages(List<RewardDTO> rewards, Map<Integer, ImageDTO> rewardImagesByIndex) {
        int index = 0;
        while (true) {
            System.out.printf("%n[리워드 #%d]%n", index + 1);
            String name = ConsoleIO.readNonBlankString("• 리워드 이름 : ");
            long price = ConsoleIO.readLongMin("• 리워드 가격 (원) : ", 1L);
            String description = ConsoleIO.readNonBlankString("• 리워드 설명 : ");
            long stock = ConsoleIO.readLongMin("• 제공 수량 (0 입력 시 무제한) : ", 0L);

            RewardDTO rewardDTO = new RewardDTO();
            rewardDTO.setName(name);
            rewardDTO.setPrice(price);
            rewardDTO.setDescription(description);
            rewardDTO.setStock(stock);
            rewards.add(rewardDTO);

            if (ConsoleIO.readYesNo("• 대표 이미지를 함께 등록하시겠습니까? (y/n) : ")) {
                ImageDTO imageDTO = promptValidImageFile();
                if (imageDTO != null) {
                    rewardImagesByIndex.put(index, imageDTO);
                }
            }

            index++;
            if (index >= DomainRules.MIN_REWARDS_PER_PROJECT) {
                if (!ConsoleIO.readYesNo("%n• 리워드를 더 추가하시겠습니까? (y/n) : ".formatted())) {
                    break;
                }
            }
        }
    }

    private ImageDTO promptValidImageFile() {
        while (true) {
            Path filePath = ConsoleIO.readPath("• 원본 이미지 로컬 파일 경로 입력 (취소하려면 엔터) : ", true);
            if (filePath == null) {
                System.out.println(" -> 이미지 첨부를 건너뜁니다.");
                return null;
            }
            if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
                ConsoleIO.printlnError("파일이 존재하지 않거나 일반 파일이 아닙니다: " + filePath);
                continue;
            }
            try {
                ImageDTO imageDTO = FileUtil.readImageFromFile(filePath);
                if (imageDTO.getType() == null) {
                    ConsoleIO.printlnError("지원하지 않는 이미지 형식입니다. (PNG, JPEG, GIF, WEBP, BMP만 허용)");
                    continue;
                }
                if (imageDTO.getImageData() == null || imageDTO.getImageData().length == 0) {
                    ConsoleIO.printlnError("이미지 파일이 비어 있습니다.");
                    continue;
                }
                if (imageDTO.getImageData().length > DomainRules.MAX_IMAGE_BYTES) {
                    ConsoleIO.printlnError("이미지 크기는 최대 5MB를 초과할 수 없습니다.");
                    continue;
                }
                // 상세 화면에서 다운로드 시 원본 디렉토리 비교에 활용하도록 업로드 원본 디렉토리 기록
                ProjectDetailCliView.recordUploadedSourceDir(filePath.toAbsolutePath().normalize().getParent());

                System.out.printf(" -> [로드 완료] 파일명: %s | 형식: %s | 크기: %,d bytes%n",
                        imageDTO.getName(), imageDTO.getType(), imageDTO.getImageData().length);
                return imageDTO;
            } catch (IOException e) {
                ConsoleIO.printlnError("이미지 파일을 읽는 중 오류가 발생했습니다: " + e.getMessage());
            }
        }
    }

    // =========================================================================
    // 2. 내 프로젝트 목록 및 상세 관리 [REQUEST 0x15 -> RESPONSE 0x0A]
    // =========================================================================

    private void handleManageMyProjects() {
        while (true) {
            List<ProjectQueryDTO> myProjects = fetchMyProjects();
            if (myProjects == null) {
                return;
            }

            System.out.println();
            ConsoleIO.printDoubleLine();
            System.out.println(" [내 프로젝트 목록]");
            ConsoleIO.printSingleLine();
            System.out.println(" 번호 | 제목 | 카테고리 | 목표금액 | 승인상태 | 진행상태 | 달성률");
            ConsoleIO.printSingleLine();

            if (myProjects.isEmpty()) {
                System.out.println(" 등록한 프로젝트가 없습니다.");
                ConsoleIO.printDoubleLine();
                return;
            }

            for (ProjectQueryDTO projectQueryDTO : myProjects) {
                Category cat = projectQueryDTO.getCategoryName();
                String catName = (cat != null) ? cat.getDisplayName() : "-";
                boolean approved = projectQueryDTO.getApprovalStatus() == ApprovalStatus.APPROVED;
                String fundingState = (approved && projectQueryDTO.getProjectFundingStatus() != null)
                        ? projectQueryDTO.getProjectFundingStatus().name()
                        : "-";
                String progressText = (approved && projectQueryDTO.getFundProgress() != null)
                        ? String.format("%.1f%%", projectQueryDTO.getFundProgress())
                        : "-";

                System.out.printf(" #%d | %s | %s | %s | %s | %s | %s%n",
                        projectQueryDTO.getProjectId(),
                        projectQueryDTO.getTitle(),
                        catName,
                        ConsoleIO.formatWon(projectQueryDTO.getGoal()),
                        projectQueryDTO.getApprovalStatus().name(),
                        fundingState,
                        progressText);
            }
            ConsoleIO.printDoubleLine();

            long selectedId = ConsoleIO.readLong("관리할 프로젝트 번호 입력 (0: 뒤로가기) > ");
            if (selectedId == 0L) {
                return;
            }

            ProjectQueryDTO selectedProject = myProjects.stream()
                    .filter(p -> p.getProjectId() != null && p.getProjectId() == selectedId)
                    .findFirst()
                    .orElse(null);

            if (selectedProject == null) {
                ConsoleIO.printlnError("본인이 등록한 프로젝트 번호만 선택할 수 있습니다.");
                continue;
            }

            showSingleProjectManageSubMenu(selectedProject);
        }
    }

    private void showSingleProjectManageSubMenu(ProjectQueryDTO selectedProject) {
        long projectId = selectedProject.getProjectId();
        while (true) {
            System.out.println();
            System.out.printf("---------------- [프로젝트 #%d (%s) 관리 메뉴] ----------------%n",
                    projectId, selectedProject.getTitle());
            System.out.println(" 1. 프로젝트 상세 보기 및 리뷰(최신순)/이미지 다운로드 [평가표 5, 14]");
            System.out.println(" 2. 프로젝트별 펀딩 현황 (총금액, 리워드 신청/남은 수량, 서포터·배송지) [평가표 4]");
            System.out.println(" 3. 반려(REJECTED) 프로젝트 사유 확인 및 수정·재신청 [평가표 3]");
            System.out.println(" 0. 내 프로젝트 목록으로 돌아가기");
            ConsoleIO.printSingleLine();

            int subChoice = ConsoleIO.readIntInRange("선택 > ", 0, 3);
            switch (subChoice) {
                case 1 -> projectDetailCliView.showProjectDetail(projectId);
                case 2 -> handleShowFundingStatus(projectId);
                case 3 -> {
                    if (handleResubmitRejectedProject(selectedProject)) {
                        return; // 재신청 성공 시 목록으로 복귀하여 변경된 상태(PENDING) 확인
                    }
                }
                case 0 -> {
                    return;
                }
            }
        }
    }

    // =========================================================================
    // 2-2. 프로젝트별 펀딩 현황 보기 [REQUEST 0x16 -> RESPONSE 0x0B]
    // =========================================================================

    private void handleShowFundingStatus(long projectId) {
        FundingStatusDTO status = fetchFundingStatus(projectId);
        if (status == null || status.getProject() == null) {
            return;
        }
        ProjectQueryDTO projectQueryDTO = status.getProject();

        System.out.println();
        ConsoleIO.printDoubleLine();
        System.out.printf(" [프로젝트별 펀딩 현황] #%d %s%n", projectQueryDTO.getProjectId(), projectQueryDTO.getTitle());
        ConsoleIO.printDoubleLine();
        System.out.printf("• 승인 상태 : %s | 진행 상태 : %s%n",
                projectQueryDTO.getApprovalStatus().name(),
                projectQueryDTO.getApprovalStatus() == ApprovalStatus.APPROVED && projectQueryDTO.getProjectFundingStatus() != null
                        ? projectQueryDTO.getProjectFundingStatus().name()
                        : "-");
        System.out.printf("• 총 펀딩 금액 : %s / 목표 금액 : %s (달성률: %.1f%%, 참여 서포터: %d명)%n",
                ConsoleIO.formatWon(projectQueryDTO.getSoldPrice()),
                ConsoleIO.formatWon(projectQueryDTO.getGoal()),
                projectQueryDTO.getFundProgress() != null ? projectQueryDTO.getFundProgress() : 0.0,
                projectQueryDTO.getSupporterCount() != null ? projectQueryDTO.getSupporterCount() : 0L);

        System.out.println();
        System.out.println("---------------- [리워드별 신청 / 남은 수량] ----------------");
        System.out.println(" 리워드ID | 리워드명 | 단가 | 제공수량 | 신청수량(SUM) | 남은수량");
        ConsoleIO.printSingleLine();
        List<RewardStatusDTO> rewards = status.getRewards();
        if (rewards == null || rewards.isEmpty()) {
            System.out.println(" 등록된 리워드가 없습니다.");
        } else {
            for (RewardStatusDTO r : rewards) {
                String initialStock = r.isUnlimited() ? "무제한" : r.getStock() + "개";
                String remainingStock = r.isUnlimited() ? "무제한" : r.getRemainingQuantity() + "개";
                System.out.printf(" #%d | %s | %s | %s | %d개 | %s%n",
                        r.getRewardId(),
                        r.getName(),
                        ConsoleIO.formatWon(r.getPrice()),
                        initialStock,
                        r.getAppliedQuantity() != null ? r.getAppliedQuantity() : 0L,
                        remainingStock);
            }
        }

        System.out.println();
        System.out.println("---------------- [후원 서포터 및 배송지 목록] ----------------");
        System.out.println(" 후원ID | 서포터 이름 | 배송지(주소) | 선택 리워드 | 수량 | 후원금액 | 후원일시");
        ConsoleIO.printSingleLine();
        List<FundingSupporterDTO> supporters = status.getSupporters();
        if (supporters == null || supporters.isEmpty()) {
            System.out.println(" 아직 참여한 서포터가 없습니다.");
        } else {
            for (FundingSupporterDTO s : supporters) {
                System.out.printf(" #%d | %s | %s | %s | %d개 | %s | %s%n",
                        s.getFundId(),
                        s.getName(),
                        s.getAddress(),
                        s.getRewardName(),
                        s.getQuantity(),
                        ConsoleIO.formatWon(s.getAmount()),
                        DateTimeUtil.formatDateTime(s.getDate()));
            }
        }
        ConsoleIO.printDoubleLine();
    }

    // =========================================================================
    // 2-3. 반려 프로젝트 사유 확인 및 수정·재신청 [REQUEST 0x12 -> RESULT]
    // =========================================================================

    private boolean handleResubmitRejectedProject(ProjectQueryDTO selectedProject) {
        long projectId = selectedProject.getProjectId();
        if (selectedProject.getApprovalStatus() != ApprovalStatus.REJECTED) {
            ConsoleIO.printlnError("반려(REJECTED) 상태인 프로젝트만 수정 및 재신청할 수 있습니다. (현재 상태: "
                    + selectedProject.getApprovalStatus().name() + ")");
            return false;
        }

        ProjectDetailDTO detail = fetchProjectDetail(projectId);
        RejectDTO latestReject = (detail != null) ? detail.getLatestRejectReason() : null;

        System.out.println();
        ConsoleIO.printDoubleLine();
        System.out.printf(" [반려된 프로젝트 #%d 거절 사유 확인]%n", projectId);
        ConsoleIO.printSingleLine();
        if (latestReject != null) {
            System.out.println("• 최근 거절 사유 : " + latestReject.getReason());
            System.out.println("• 거절 일시 : " + DateTimeUtil.formatDateTime(latestReject.getCreatedAt()));
        } else {
            System.out.println("• 등록된 거절 사유 이력이 없습니다.");
        }
        ConsoleIO.printDoubleLine();

        if (!ConsoleIO.readYesNo("• 프로젝트를 수정하여 재신청하시겠습니까? (y/n) : ")) {
            System.out.println("=> [취소] 요청을 취소했습니다.");
            return false;
        }

        System.out.println();
        System.out.println("---------------- [Step 1. 수정할 프로젝트 기본 정보 입력] ----------------");
        ProjectDTO updatedProject = promptProjectBasicInfo();
        updatedProject.setProjectId(projectId);

        System.out.println();
        System.out.println("---------------- [Step 2. 교체할 리워드 및 대표 이미지 입력 (최소 2개)] ----------------");
        List<RewardDTO> newRewards = new ArrayList<>();
        Map<Integer, ImageDTO> newRewardImages = new HashMap<>();
        promptRewardsAndImages(newRewards, newRewardImages);

        ConsoleIO.printSingleLine();
        if (!ConsoleIO.readYesNo("• 위 내용으로 수정 및 재신청하시겠습니까? (y/n) : ")) {
            System.out.println("=> [취소] 요청을 취소했습니다.");
            return false;
        }

        RequestProjectResubmitPacket request = new RequestProjectResubmitPacket();
        request.setProject(updatedProject);
        request.setRewards(newRewards);
        uploadRewardImages(newRewardImages);       // 이미지 조각을 먼저 보내고, 재신청 요청은 그 뒤에
        return sendResultRequest(request,
                String.format("프로젝트 #%d 수정 및 재신청이 완료되었습니다! (현재 상태: PENDING)", projectId),
                timeoutFor(newRewardImages));
    }

    private ProjectDetailDTO fetchProjectDetail(long projectId) {
        RequestProjectDetailPacket request = new RequestProjectDetailPacket();
        request.setProjectId(projectId);
        try {
            Packet reply = connector.request(request);
            if (reply instanceof ResponseProjectDetailPacket response) {
                return response.getDetail();
            }
            printFailure(reply);
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다.");
        } catch (Exception e) {
            ConsoleIO.printlnError("프로젝트 상세 조회 중 오류가 발생했습니다: " + e.getMessage());
        }
        return null;
    }

    // =========================================================================
    // 네트워크 요청 헬퍼 (패킷 0x15, 0x16, 0x09 등)
    // =========================================================================

    private List<ProjectQueryDTO> fetchMyProjects() {
        RequestMyProjectsPacket request = new RequestMyProjectsPacket();

        try {
            Packet reply = connector.request(request);
            if (reply instanceof ResponseMyProjectsPacket response) {
                return new ArrayList<>(response.getProjects());
            }
            printFailure(reply);
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다.");
        } catch (Exception e) {
            ConsoleIO.printlnError("내 프로젝트 목록 조회 중 오류가 발생했습니다: " + e.getMessage());
        }

        return null;
    }

    private FundingStatusDTO fetchFundingStatus(long projectId) {
        RequestFundingStatusPacket request = new RequestFundingStatusPacket();

        request.setProjectId(projectId);

        try {
            Packet reply = connector.request(request);
            if (reply instanceof ResponseFundingStatusPacket response) {
                return response.getFundingStatus();
            }
            printFailure(reply);
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다.");
        } catch (Exception e) {
            ConsoleIO.printlnError("펀딩 현황 조회 중 오류가 발생했습니다: " + e.getMessage());
        }

        return null;
    }

    // 리워드 이미지를 조각으로 나눠 먼저 보냄 (조각 id = 리워드 순번)
    // 조각에는 응답이 없고, 성공·실패는 이어서 보내는 등록·재신청 요청의 결과로 받음
    private void uploadRewardImages(Map<Integer, ImageDTO> images) {
        if (images.isEmpty()) {
            return;
        }
        System.out.printf("=> 리워드 이미지 %d장을 전송합니다...%n", images.size());
        for (Map.Entry<Integer, ImageDTO> entry : images.entrySet()) {
            for (RequestImageChunkPacket chunk : ImageTransfer.toRequestChunks(entry.getKey(), entry.getValue())) {
                connector.sendPacket(chunk);
            }
        }
    }

    // 이미지가 있으면 업로드 시간까지 기다림
    private long timeoutFor(Map<Integer, ImageDTO> images) {
        return images.isEmpty() ? NetworkConstants.TIMEOUT_MS : NetworkConstants.IMAGE_TIMEOUT_MS;
    }

    private boolean sendResultRequest(Packet request, String successMessage) {
        return sendResultRequest(request, successMessage, NetworkConstants.TIMEOUT_MS);
    }

    private boolean sendResultRequest(Packet request, String successMessage, long timeoutMs) {
        try {
            Packet reply = connector.request(request, timeoutMs);
            if (reply instanceof ResultSuccessPacket) {
                ConsoleIO.printlnSuccess(successMessage);
                return true;
            }
            printFailure(reply);
            return false;
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다.");
            return false;
        } catch (Exception e) {
            ConsoleIO.printlnError("서버 통신 중 오류가 발생했습니다: " + e.getMessage());
            return false;
        }
    }

    private void printFailure(Packet reply) {
        if (reply instanceof ResultFailedPacket failed) {
            ConsoleIO.printlnError(failed.getReason());
        } else {
            ConsoleIO.printlnError("예상하지 못한 서버 응답입니다: " + reply.getClass().getSimpleName());
        }
    }

}