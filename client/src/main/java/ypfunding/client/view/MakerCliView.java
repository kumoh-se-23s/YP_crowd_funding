package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.session.ClientSession;
import ypfunding.client.util.ConsoleIO;
import ypfunding.client.util.ReplyPrinter;
import ypfunding.client.util.TextTable;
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
import ypfunding.common.protocol.packets.result.ResultSuccessPacket;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.common.type.Category;
import ypfunding.common.util.DateTimeUtil;
import ypfunding.common.util.FileUtil;
import ypfunding.common.util.GoalUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * - [1·2] 프로젝트 기본 정보 + 단일 카테고리 + 리워드(최소 2개) 및 대표 이미지 등록 신청 (0x11)
 * - [3] 반려된 프로젝트 거절 사유 확인 및 수정·재신청 (0x12)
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
            ConsoleIO.clearScreen();
            ConsoleIO.printDoubleLine();
            System.out.printf(" [메이커 메인 메뉴] 로그인: %s (%s)%n",
                    ClientSession.getUserDto().getName(),
                    ClientSession.getUserType().getDisplayName());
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
        ConsoleIO.clearScreen();
        ConsoleIO.printTitle("프로젝트 등록 신청");
        System.out.println("---------------- [1. 프로젝트 기본 정보 등록] ----------------");
        ProjectDTO projectDTO = promptProjectBasicInfo();

        System.out.println();
        System.out.println("---------------- [2. 리워드 및 대표 이미지 등록 (최소 2개)] ----------------");
        List<RewardDTO> rewards = new ArrayList<>();
        Map<Integer, ImageDTO> rewardImagesByIndex = new HashMap<>();
        promptRewardsAndImages(rewards, rewardImagesByIndex);
        adjustGoalIfUnreachable(projectDTO, rewards);

        ConsoleIO.printSingleLine();
        if (!ConsoleIO.readYesNo("· 위 내용으로 프로젝트 등록을 신청하시겠습니까? (y/n) : ")) {
            ConsoleIO.printlnCancel("요청을 취소했습니다.");
            return;
        }

        RequestProjectCreatePacket request = new RequestProjectCreatePacket();
        request.setProject(projectDTO);
        request.setRewards(rewards);

        uploadRewardImages(rewardImagesByIndex);   // 이미지 조각을 먼저 보내고, 등록 요청은 그 뒤에
        sendResultRequest(request, "프로젝트 등록 신청이 완료되었습니다! (상태: 승인 대기)", timeoutFor(rewardImagesByIndex));
    }

    /**
     * 수량 제한 리워드만 있을 때, 리워드를 모두 팔아도 목표 금액에 못 미치면 목표 금액을 다시 입력받는다.
     * (무제한 리워드가 하나라도 있으면 상한이 없으므로 그대로 둔다)
     */
    private void adjustGoalIfUnreachable(ProjectDTO projectDTO, List<RewardDTO> rewards) {
        Long max = GoalUtil.maxReachableAmount(rewards);
        if (max == null || projectDTO.getGoal() <= max) {
            return;
        }
        System.out.println();
        ConsoleIO.printlnError(String.format(Locale.KOREA,
                "목표 금액(%,d원)이 리워드를 모두 판매했을 때의 금액(%,d원)보다 큽니다.", projectDTO.getGoal(), max));
        long goal = ConsoleIO.readLongInRange(
                String.format(Locale.KOREA, "· 목표 금액 다시 입력 (1 ~ %,d원) : ", max), 1L, max);
        projectDTO.setGoal(goal);
    }

    private ProjectDTO promptProjectBasicInfo() {
        String title = ConsoleIO.readNonBlankString("· 프로젝트 제목 (최대 " + DomainRules.MAX_PROJECT_TITLE_LENGTH + "자) : ");
        String description = ConsoleIO.readNonBlankString("· 프로젝트 설명 : ");
        Category category = ConsoleIO.selectSingleCategory();
        long goal = ConsoleIO.readLongMin("· 목표 금액 (원) : ", 1L);
        int duration = ConsoleIO.readIntInRange("· 펀딩 기간 (일) : ", 1, 3650);

        ProjectDTO dto = new ProjectDTO();
        dto.setTitle(title);
        dto.setDescription(description);
        dto.setCategoryName(category);
        dto.setGoal(goal);
        dto.setDuration(duration);
        return dto;
    }

    // 리워드를 최소 개수(2개)까지는 바로 입력, 그 뒤로는 더 추가할지 묻기
    private void promptRewardsAndImages(List<RewardDTO> rewards, Map<Integer, ImageDTO> rewardImagesByIndex) {
        while (rewards.size() < DomainRules.MIN_REWARDS_PER_PROJECT
                || ConsoleIO.readYesNo("%n· 리워드를 더 추가하시겠습니까? (y/n) : ".formatted())) {
            promptOneNewReward(rewards, rewardImagesByIndex);
        }
    }

    private void promptOneNewReward(List<RewardDTO> rewards, Map<Integer, ImageDTO> rewardImagesByIndex) {
        int index = rewards.size();
        System.out.printf("%n[리워드 #%d]%n", index + 1);
        String name = ConsoleIO.readNonBlankString("· 리워드 이름 : ");
        long price = ConsoleIO.readLongMin("· 리워드 가격 (원) : ", 1L);
        String description = ConsoleIO.readNonBlankString("· 리워드 설명 : ");
        long stock = ConsoleIO.readLongMin("· 제공 수량 (0 입력 시 무제한) : ", 0L);

        RewardDTO rewardDTO = new RewardDTO();
        rewardDTO.setName(name);
        rewardDTO.setPrice(price);
        rewardDTO.setDescription(description);
        rewardDTO.setStock(stock);
        rewards.add(rewardDTO);

        if (ConsoleIO.readYesNo("· 대표 이미지를 함께 등록하시겠습니까? (y/n) : ")) {
            ImageDTO imageDTO = promptValidImageFile();
            if (imageDTO != null) {
                rewardImagesByIndex.put(index, imageDTO);
            }
        }
    }

    private ImageDTO promptValidImageFile() {
        while (true) {
            Path filePath = ConsoleIO.readPath("· 원본 이미지 로컬 파일 경로 입력 (취소하려면 엔터) : ", true);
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
                ReplyPrinter.printError("이미지 파일을 읽는", e);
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

            ConsoleIO.clearScreen();
            ConsoleIO.printTitle("내 프로젝트 목록");
            if (myProjects.isEmpty()) {
                System.out.println(" 등록한 프로젝트가 없습니다.");
                ConsoleIO.printDoubleLine();
                ConsoleIO.waitEnter();
                return;
            }

            TextTable table = new TextTable("번호", "ID", "제목", "카테고리", "목표 금액", "승인 상태", "진행 상태", "달성률")
                    .alignRight(0, 1, 4, 7);
            for (int i = 0; i < myProjects.size(); i++) {
                ProjectQueryDTO projectQueryDTO = myProjects.get(i);
                Category cat = projectQueryDTO.getCategoryName();
                boolean approved = projectQueryDTO.getApprovalStatus() == ApprovalStatus.APPROVED;
                String fundingState = (approved && projectQueryDTO.getProjectFundingStatus() != null)
                        ? projectQueryDTO.getProjectFundingStatus().getDisplayName()
                        : "-";
                String progressText = (approved && projectQueryDTO.getFundProgress() != null)
                        ? String.format("%.1f%%", projectQueryDTO.getFundProgress())
                        : "-";
                table.addRow(i + 1,
                        "#" + projectQueryDTO.getProjectId(),
                        projectQueryDTO.getTitle(),
                        cat != null ? cat.getDisplayName() : "-",
                        ConsoleIO.formatWon(projectQueryDTO.getGoal()),
                        projectQueryDTO.getApprovalStatus().getDisplayName(),
                        fundingState,
                        progressText);
            }
            table.print();
            ConsoleIO.printDoubleLine();

            int no = ConsoleIO.readIntInRange(
                    String.format("관리할 프로젝트 번호 입력 (1 ~ %d, 0: 뒤로가기) > ", myProjects.size()),
                    0, myProjects.size(),
                    String.format("내 프로젝트 목록의 번호(1 ~ %d)만 선택할 수 있습니다.", myProjects.size()));
            if (no == 0) {
                return;
            }
            showSingleProjectManageSubMenu(myProjects.get(no - 1));
        }
    }

    private void showSingleProjectManageSubMenu(ProjectQueryDTO selectedProject) {
        long projectId = selectedProject.getProjectId();
        while (true) {
            ConsoleIO.clearScreen();
            System.out.printf("---------------- [프로젝트 #%d (%s) 관리 메뉴] ----------------%n",
                    projectId, selectedProject.getTitle());
            System.out.println(" 1. 프로젝트 상세 보기 및 리뷰(최신순)/이미지 다운로드");
            System.out.println(" 2. 프로젝트별 펀딩 현황 (총금액, 리워드 신청/남은 수량, 서포터·배송지)");
            System.out.println(" 3. 반려 사유 확인 및 수정·재신청");
            System.out.println(" 0. 내 프로젝트 목록으로 돌아가기");
            ConsoleIO.printSingleLine();

            int subChoice = ConsoleIO.readIntInRange("선택 > ", 0, 3);
            switch (subChoice) {
                case 1 -> projectDetailCliView.showProjectDetail(projectId);
                case 2 -> handleShowFundingStatus(projectId);
                case 3 -> {
                    if (handleResubmitRejectedProject(selectedProject)) {
                        return; // 재신청 성공 시 목록으로 복귀하여 변경된 상태(승인 대기) 확인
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

        ConsoleIO.clearScreen();
        ConsoleIO.printDoubleLine();
        System.out.printf(" [프로젝트별 펀딩 현황] #%d %s%n", projectQueryDTO.getProjectId(), projectQueryDTO.getTitle());
        ConsoleIO.printDoubleLine();
        System.out.printf("· 승인 상태 : %s | 진행 상태 : %s%n",
                projectQueryDTO.getApprovalStatus().getDisplayName(),
                projectQueryDTO.getApprovalStatus() == ApprovalStatus.APPROVED && projectQueryDTO.getProjectFundingStatus() != null
                        ? projectQueryDTO.getProjectFundingStatus().getDisplayName()
                        : "-");
        System.out.printf("· 총 펀딩 금액 : %s / 목표 금액 : %s (달성률: %.1f%%, 참여 서포터: %d명)%n",
                ConsoleIO.formatWon(projectQueryDTO.getSoldPrice()),
                ConsoleIO.formatWon(projectQueryDTO.getGoal()),
                projectQueryDTO.getFundProgress() != null ? projectQueryDTO.getFundProgress() : 0.0,
                projectQueryDTO.getSupporterCount() != null ? projectQueryDTO.getSupporterCount() : 0L);

        System.out.println();
        System.out.println("---------------- [리워드별 신청 / 남은 수량] ----------------");
        List<RewardStatusDTO> rewards = status.getRewards();
        if (rewards == null || rewards.isEmpty()) {
            System.out.println(" 등록된 리워드가 없습니다.");
        } else {
            TextTable table = new TextTable("번호", "리워드명", "단가", "제공수량", "신청수량", "남은수량")
                    .alignRight(0, 2, 3, 4, 5);
            for (int i = 0; i < rewards.size(); i++) {
                RewardStatusDTO r = rewards.get(i);
                table.addRow(i + 1,
                        r.getName(),
                        ConsoleIO.formatWon(r.getPrice()),
                        r.isUnlimited() ? "무제한" : r.getStock() + "개",
                        (r.getAppliedQuantity() != null ? r.getAppliedQuantity() : 0L) + "개",
                        r.isUnlimited() ? "무제한" : r.getRemainingQuantity() + "개");
            }
            table.print();
        }

        System.out.println();
        System.out.println("---------------- [후원 서포터 및 배송지 목록] ----------------");
        List<FundingSupporterDTO> supporters = status.getSupporters();
        if (supporters == null || supporters.isEmpty()) {
            System.out.println(" 아직 참여한 서포터가 없습니다.");
        } else {
            TextTable table = new TextTable("번호", "서포터 이름", "배송지(주소)", "선택 리워드", "수량", "후원금액", "후원일시")
                    .alignRight(0, 4, 5);
            for (int i = 0; i < supporters.size(); i++) {
                FundingSupporterDTO s = supporters.get(i);
                table.addRow(i + 1,
                        s.getName(),
                        s.getAddress(),
                        s.getRewardName(),
                        s.getQuantity() + "개",
                        ConsoleIO.formatWon(s.getAmount()),
                        DateTimeUtil.formatDateTime(s.getDate()));
            }
            table.print();
        }
        ConsoleIO.printDoubleLine();
        ConsoleIO.waitEnter();
    }

    // =========================================================================
    // 2-3. 반려 프로젝트 사유 확인 및 수정·재신청 [REQUEST 0x12 -> RESULT]
    // =========================================================================

    private boolean handleResubmitRejectedProject(ProjectQueryDTO selectedProject) {
        long projectId = selectedProject.getProjectId();
        if (selectedProject.getApprovalStatus() != ApprovalStatus.REJECTED) {
            ConsoleIO.printlnError("반려 상태인 프로젝트만 수정 및 재신청할 수 있습니다. (현재 상태: "
                    + selectedProject.getApprovalStatus().getDisplayName() + ")");
            return false;
        }

        ProjectDetailDTO detail = fetchProjectDetail(projectId);
        if (detail == null || detail.getProject() == null) {
            return false; // 기존 정보를 불러오지 못하면 수정 화면을 열지 않는다 (실패 문구는 이미 출력)
        }
        RejectDTO latestReject = detail.getLatestRejectReason();

        ConsoleIO.clearScreen();
        ConsoleIO.printDoubleLine();
        System.out.printf(" [반려된 프로젝트 #%d 거절 사유 확인]%n", projectId);
        ConsoleIO.printSingleLine();
        if (latestReject != null) {
            System.out.println("· 최근 거절 사유 : " + latestReject.getReason());
            System.out.println("· 거절 일시 : " + DateTimeUtil.formatDateTime(latestReject.getCreatedAt()));
        } else {
            System.out.println("· 등록된 거절 사유 이력이 없습니다.");
        }
        ConsoleIO.printDoubleLine();

        if (!ConsoleIO.readYesNo("· 프로젝트를 수정하여 재신청하시겠습니까? (y/n) : ")) {
            ConsoleIO.printlnCancel("요청을 취소했습니다.");
            return false;
        }

        System.out.println();
        System.out.println("---------------- [1. 수정할 프로젝트 기본 정보 입력] ----------------");
        System.out.println(" 그냥 Enter를 누르면 기존 내용을 그대로 사용합니다.");
        ProjectDTO updatedProject = promptProjectBasicInfoOrKeep(detail);
        updatedProject.setProjectId(projectId);

        System.out.println();
        System.out.println("---------------- [2. 리워드 및 대표 이미지 수정 (최소 2개)] ----------------");
        List<RewardDTO> newRewards = new ArrayList<>();
        Map<Integer, ImageDTO> newRewardImages = new HashMap<>();
        promptExistingRewardsOrKeep(detail, newRewards, newRewardImages);
        promptRewardsAndImages(newRewards, newRewardImages);
        adjustGoalIfUnreachable(updatedProject, newRewards);

        ConsoleIO.printSingleLine();
        if (!ConsoleIO.readYesNo("· 위 내용으로 수정 및 재신청하시겠습니까? (y/n) : ")) {
            ConsoleIO.printlnCancel("요청을 취소했습니다.");
            return false;
        }

        RequestProjectResubmitPacket request = new RequestProjectResubmitPacket();
        request.setProject(updatedProject);
        request.setRewards(newRewards);
        uploadRewardImages(newRewardImages);       // 이미지 조각을 먼저 보내고, 재신청 요청은 그 뒤에
        return sendResultRequest(request,
                String.format("프로젝트 #%d 수정 및 재신청이 완료되었습니다! (현재 상태: 승인 대기)", projectId),
                timeoutFor(newRewardImages));
    }

    // 재신청 기본 정보: 항목마다 기존 내용을 보여주고, Enter면 그대로 쓴다
    private ProjectDTO promptProjectBasicInfoOrKeep(ProjectDetailDTO detail) {
        ProjectDTO old = detail.getProject();
        Category oldCategory = detail.getCategoryName() != null ? detail.getCategoryName() : old.getCategoryName();

        String title = ConsoleIO.readStringOrKeep(
                "· 프로젝트 제목 (최대 " + DomainRules.MAX_PROJECT_TITLE_LENGTH + "자, Enter: 유지) : ", old.getTitle());
        String description = ConsoleIO.readStringOrKeep("· 프로젝트 설명 (Enter: 유지) : ", old.getDescription());
        Category category = oldCategory != null
                ? ConsoleIO.selectCategoryOrKeep(oldCategory)
                : ConsoleIO.selectSingleCategory();
        long goal = ConsoleIO.readLongOrKeep("· 목표 금액 (원, Enter: 유지) : ", 1L,
                old.getGoal(), ConsoleIO.formatWon(old.getGoal()));
        int duration = ConsoleIO.readIntOrKeep("· 펀딩 기간 (일, Enter: 유지) : ", 1, 3650,
                old.getDuration(), old.getDuration() + "일");

        ProjectDTO dto = new ProjectDTO();
        dto.setTitle(title);
        dto.setDescription(description);
        dto.setCategoryName(category);
        dto.setGoal(goal);
        dto.setDuration(duration);
        return dto;
    }

    /**
     * 재신청 리워드: 기존 리워드를 하나씩 보여주며 항목마다 Enter면 그대로 쓴다.
     * 이름에 '삭제'를 입력하면 그 리워드는 빼고, 기존 대표 이미지는 유지를 고르면 서버에서 받아 다시 올린다.
     */
    private void promptExistingRewardsOrKeep(ProjectDetailDTO detail, List<RewardDTO> rewards,
                                             Map<Integer, ImageDTO> rewardImagesByIndex) {
        List<RewardDTO> oldRewards = detail.getRewards() != null ? detail.getRewards() : List.of();
        List<Long> imageRewardIds = detail.getRewardIdsWithImage() != null ? detail.getRewardIdsWithImage() : List.of();

        for (int i = 0; i < oldRewards.size(); i++) {
            RewardDTO old = oldRewards.get(i);
            System.out.printf("%n[기존 리워드 #%d] %s%n", i + 1, old.getName());

            String name = ConsoleIO.readStringOrKeep(
                    "· 리워드 이름 (Enter: 유지, '삭제' 입력 시 이 리워드 제외) : ", old.getName());
            if (name.equals("삭제")) {
                System.out.println(" -> 이 리워드를 제외합니다.");
                continue;
            }
            long price = ConsoleIO.readLongOrKeep("· 리워드 가격 (원, Enter: 유지) : ", 1L,
                    old.getPrice(), ConsoleIO.formatWon(old.getPrice()));
            String description = ConsoleIO.readStringOrKeep("· 리워드 설명 (Enter: 유지) : ", old.getDescription());
            long oldStock = old.getStock() != null ? old.getStock() : DomainRules.UNLIMITED_STOCK;
            long stock = ConsoleIO.readLongOrKeep("· 제공 수량 (0 입력 시 무제한, Enter: 유지) : ", 0L,
                    oldStock, oldStock == DomainRules.UNLIMITED_STOCK ? "무제한" : oldStock + "개");

            RewardDTO reward = new RewardDTO();
            reward.setName(name);
            reward.setPrice(price);
            reward.setDescription(description);
            reward.setStock(stock);
            int index = rewards.size();
            rewards.add(reward);

            ImageDTO image = promptImageOrKeep(old.getRewardId(), imageRewardIds.contains(old.getRewardId()));
            if (image != null) {
                rewardImagesByIndex.put(index, image);
            }
        }

        if (rewards.size() < DomainRules.MIN_REWARDS_PER_PROJECT) {
            System.out.printf("%n 리워드는 최소 %d개가 필요합니다. 새 리워드를 입력해 주세요.%n",
                    DomainRules.MIN_REWARDS_PER_PROJECT);
        }
    }

    // 기존 대표 이미지: 있으면 Enter 유지 / 1 교체 / 2 삭제, 없으면 새로 등록할지 묻는다 (Enter = 없음 유지)
    private ImageDTO promptImageOrKeep(long oldRewardId, boolean hasImage) {
        if (!hasImage) {
            ConsoleIO.printCurrent("대표 이미지 없음");
            String input = ConsoleIO.readLine("· 대표 이미지를 새로 등록하시겠습니까? (y/n, Enter: 유지) : ");
            return input.equalsIgnoreCase("y") || input.equalsIgnoreCase("yes") ? promptValidImageFile() : null;
        }

        ConsoleIO.printCurrent("대표 이미지 있음");
        while (true) {
            String input = ConsoleIO.readLine("· 대표 이미지 (Enter: 유지, 1: 새 이미지로 교체, 2: 이미지 삭제) : ");
            switch (input) {
                case "" -> {
                    ImageDTO kept = projectDetailCliView.fetchRewardImage(oldRewardId);
                    if (kept != null) {
                        System.out.println(" -> 기존 이미지를 유지합니다.");
                        return kept;
                    }
                    ConsoleIO.printlnError("기존 이미지를 불러오지 못했습니다. 교체하거나 삭제를 선택해 주세요.");
                }
                case "1" -> {
                    return promptValidImageFile();
                }
                case "2" -> {
                    System.out.println(" -> 대표 이미지를 삭제합니다.");
                    return null;
                }
                default -> ConsoleIO.printlnError("Enter, 1, 2 중 하나를 입력해 주세요.");
            }
        }
    }

    private ProjectDetailDTO fetchProjectDetail(long projectId) {
        RequestProjectDetailPacket request = new RequestProjectDetailPacket();
        request.setProjectId(projectId);
        try {
            Packet reply = connector.request(request);
            if (reply instanceof ResponseProjectDetailPacket response) {
                return response.getDetail();
            }
            ReplyPrinter.printFailure(reply);
        } catch (TimeoutException e) {
            ReplyPrinter.printTimeout();
        } catch (Exception e) {
            ReplyPrinter.printError("프로젝트 상세 조회", e);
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
            ReplyPrinter.printFailure(reply);
        } catch (TimeoutException e) {
            ReplyPrinter.printTimeout();
        } catch (Exception e) {
            ReplyPrinter.printError("내 프로젝트 목록 조회", e);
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
            ReplyPrinter.printFailure(reply);
        } catch (TimeoutException e) {
            ReplyPrinter.printTimeout();
        } catch (Exception e) {
            ReplyPrinter.printError("펀딩 현황 조회", e);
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
            ReplyPrinter.printFailure(reply);
            return false;
        } catch (TimeoutException e) {
            ReplyPrinter.printTimeout();
            return false;
        } catch (Exception e) {
            ReplyPrinter.printError("서버 통신", e);
            return false;
        }
    }
}
