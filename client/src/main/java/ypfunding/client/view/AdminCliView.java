package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.session.ClientSession;
import ypfunding.client.util.ConsoleIO;
import ypfunding.common.dto.FundingStatusDTO;
import ypfunding.common.dto.FundingSupporterDTO;
import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.dto.RewardStatusDTO;
import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.request.RequestAllProjectsPacket;
import ypfunding.common.protocol.packets.request.RequestFundingStatusPacket;
import ypfunding.common.protocol.packets.request.RequestPendingProjectsPacket;
import ypfunding.common.protocol.packets.request.RequestProjectApprovePacket;
import ypfunding.common.protocol.packets.request.RequestProjectRejectPacket;
import ypfunding.common.protocol.packets.response.ResponseAllProjectsPacket;
import ypfunding.common.protocol.packets.response.ResponseFundingStatusPacket;
import ypfunding.common.protocol.packets.response.ResponsePendingProjectsPacket;
import ypfunding.common.protocol.packets.result.ResultFailedPacket;
import ypfunding.common.protocol.packets.result.ResultSuccessPacket;
import ypfunding.common.type.AdminSortType;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.common.type.Category;
import ypfunding.common.util.DateTimeUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeoutException;

/**
 * 관리자(ADMIN) 전용 CLI 화면 (B 담당 — 평가표 6, 7, 8, 9).
 * - [6] 신청 대기(PENDING) 프로젝트 목록 조회 및 승인 처리 (0x18, 0x19) -> 성공 시 관리자 메뉴 복귀
 * - [7] 신청 대기(PENDING) 프로젝트 거절 및 거절 사유 작성 (0x1A) -> 성공 시 관리자 메뉴 복귀
 * - [8·9] 승인된 전체 프로젝트 펀딩 현황 조회(기본 최신순 START_DATE DESC) 및 다중 기준 오름/내림차순 정렬 (0x1B),
 *         특정 프로젝트의 개설자(메이커) 및 후원자 상세 정보 조회
 */
public class AdminCliView {

    private final ClientNetworkConnector connector;
    private final AuthCliView authCliView;
    private final ProjectDetailCliView projectDetailCliView;

    public AdminCliView(
            ClientNetworkConnector connector,
            AuthCliView authCliView,
            ProjectDetailCliView projectDetailCliView) {
        this.connector = connector;
        this.authCliView = authCliView;
        this.projectDetailCliView = projectDetailCliView;
    }

    /**
     * 관리자 메인 메뉴를 출력하고 선택한 기능을 수행한다.
     */
    public void showMainMenu() {
        while (ClientSession.isLoggedIn()) {
            System.out.println();
            ConsoleIO.printDoubleLine();
            System.out.printf(" [관리자 메인 메뉴] 로그인: %s (%s)%n",
                    ClientSession.getUserDto().getName(),
                    ClientSession.getUserType().name());
            ConsoleIO.printDoubleLine();
            System.out.println(" 1. 신청 대기(PENDING) 프로젝트 심사 (승인 / 거절 및 사유 작성) [평가표 6, 7]");
            System.out.println(" 2. 승인된 프로젝트 전체 펀딩 현황 조회 및 정렬 [평가표 8, 9]");
            System.out.println(" 0. 로그아웃");
            ConsoleIO.printSingleLine();

            int choice = ConsoleIO.readIntInRange("선택 > ", 0, 2);
            switch (choice) {
                case 1 -> handlePendingProjectsReview();
                case 2 -> handleApprovedProjectsFundingStatus();
                case 0 -> {
                    authCliView.logout();
                    return;
                }
            }
        }
    }

    // =========================================================================
    // 1. 신청 대기(PENDING) 프로젝트 심사 [REQUEST 0x18, 0x19, 0x1A]
    // =========================================================================

    private void handlePendingProjectsReview() {
        while (true) {
            List<ProjectQueryDTO> pendingList = fetchPendingProjects();
            if (pendingList == null) {
                return;
            }
            pendingList.sort(Comparator.comparing(ProjectQueryDTO::getProjectId));

            System.out.println();
            System.out.println("================ [승인 대기(PENDING) 프로젝트 목록] ================");
            System.out.println(" 번호 | 메이커ID | 제목 | 카테고리 | 목표금액 | 기간");
            System.out.println("--------------------------------------------------------------------");

            if (pendingList.isEmpty()) {
                System.out.println(" 현재 승인 대기(PENDING) 중인 프로젝트가 없습니다.");
                System.out.println("====================================================================");
                return;
            }

            for (ProjectQueryDTO projectQueryDTO : pendingList) {
                Category cat = projectQueryDTO.getCategoryName();
                String catName = (cat != null) ? cat.getDisplayName() : "-";
                System.out.printf(" #%d | %d | %s | %s | %s | %d일%n",
                        projectQueryDTO.getProjectId(),
                        projectQueryDTO.getUserId(),
                        projectQueryDTO.getTitle(),
                        catName,
                        ConsoleIO.formatWon(projectQueryDTO.getGoal()),
                        projectQueryDTO.getDuration());
            }
            System.out.println("====================================================================");

            long projectId = ConsoleIO.readLong("심사할 프로젝트 번호 입력 (0: 뒤로가기) > ");
            if (projectId == 0L) {
                return;
            }

            ProjectQueryDTO selected = pendingList.stream()
                    .filter(projectQueryDTO -> projectQueryDTO.getProjectId() != null && projectQueryDTO.getProjectId() == projectId)
                    .findFirst()
                    .orElse(null);

            if (selected == null) {
                ConsoleIO.printlnError("승인 대기 목록에 있는 프로젝트 번호만 선택할 수 있습니다.");
                continue;
            }

            boolean decided = reviewSinglePendingProject(projectId);
            if (decided) {
                return;
            }
        }
    }

    /**
     * 선택한 PENDING 프로젝트 1건에 대해 상세 확인, 승인, 거절을 수행한다.
     *
     * @return 승인 또는 거절 처리가 성공했으면 true (관리자 메인 메뉴 복귀용), 아니면 false
     */
    private boolean reviewSinglePendingProject(long projectId) {
        while (true) {
            System.out.println();
            System.out.println(" 1. 프로젝트 상세 및 리워드 확인");
            System.out.println(" 2. 프로젝트 승인 (APPROVED 전환 및 시작일 기록)");
            System.out.println(" 3. 프로젝트 거절 (REJECTED 전환 및 거절 사유 등록)");
            System.out.println(" 0. 뒤로가기");

            int choice = ConsoleIO.readIntInRange("선택 > ", 0, 3);
            switch (choice) {
                case 1 -> projectDetailCliView.showProjectDetail(projectId);
                case 2 -> {
                    RequestProjectApprovePacket request = new RequestProjectApprovePacket();
                    request.setProjectId(projectId);
                    if (sendResultRequest(request,
                            String.format("프로젝트 #%d가 승인(APPROVED) 처리되었으며 펀딩이 시작되었습니다.", projectId))) {
                        return true;
                    }
                }
                case 3 -> {
                    String reason = ConsoleIO.readNonBlankString("• 거절 사유 입력 : ");
                    RequestProjectRejectPacket request = new RequestProjectRejectPacket();
                    request.setProjectId(projectId);
                    request.setReason(reason);
                    if (sendResultRequest(request,
                            String.format("프로젝트 #%d가 거절(REJECTED) 처리되었으며 사유가 저장되었습니다.", projectId))) {
                        return true;
                    }
                }
                case 0 -> {
                    return false;
                }
            }
        }
    }

    // =========================================================================
    // 2. 승인된 전체 프로젝트 펀딩 현황 조회 및 정렬 [REQUEST 0x1B -> RESPONSE 0x0E]
    // =========================================================================

    private void handleApprovedProjectsFundingStatus() {
        AdminSortType currentSortType = AdminSortType.LATEST;
        boolean ascending = false; // 기본: 최신순 내림차순(START_DATE DESC)

        while (true) {
            List<ProjectQueryDTO> allProjects = fetchAllProjects();
            if (allProjects == null) {
                return;
            }
            List<ProjectQueryDTO> approvedProjects = new ArrayList<>();
            for (ProjectQueryDTO projectQueryDTO : allProjects) {
                if (projectQueryDTO.getApprovalStatus() == ApprovalStatus.APPROVED) {
                    approvedProjects.add(projectQueryDTO);
                }
            }

            sortApprovedProjects(approvedProjects, currentSortType, ascending);

            String sortHeader = String.format("%s %s",
                    currentSortType.getDisplayName(),
                    ascending ? "오름차순(ASC)" : "내림차순(DESC)");

            System.out.println();
            System.out.printf("================ [관리자 펀딩 현황 (현재 정렬: %s)] ================%n", sortHeader);
            System.out.println(" 번호 | 제목 | 상태 | 총 펀딩 금액 | 목표 금액 | 달성률 | 서포터 수 | 시작일");
            System.out.println("-------------------------------------------------------------------------------------------");

            if (approvedProjects.isEmpty()) {
                System.out.println(" 승인된 프로젝트가 없습니다.");
            } else {
                for (ProjectQueryDTO projectQueryDTO : approvedProjects) {
                    String statusName = projectQueryDTO.getProjectFundingStatus() != null
                            ? projectQueryDTO.getProjectFundingStatus().name()
                            : "-";
                    double progress = projectQueryDTO.getFundProgress() != null ? projectQueryDTO.getFundProgress() : 0.0;
                    long supporters = projectQueryDTO.getSupporterCount() != null ? projectQueryDTO.getSupporterCount() : 0L;
                    System.out.printf(" #%d | %s | %s | %s | %s | %.1f%% | %d명 | %s%n",
                            projectQueryDTO.getProjectId(),
                            projectQueryDTO.getTitle(),
                            statusName,
                            ConsoleIO.formatWon(projectQueryDTO.getSoldPrice()),
                            ConsoleIO.formatWon(projectQueryDTO.getGoal()),
                            progress,
                            supporters,
                            DateTimeUtil.formatDate(projectQueryDTO.getStartDate()));
                }
            }
            System.out.println("===========================================================================================");
            System.out.println(" [하위 메뉴]");
            System.out.println(" 1. 정렬 기준 변경 (총 펀딩 금액순 / 달성률순 / 서포터 수순 / 최신순 — 오름·내림차순) [평가표 9]");
            System.out.println(" 2. 특정 프로젝트의 개설자 및 후원자 상세 정보 조회");
            System.out.println(" 0. 뒤로가기");

            int choice = ConsoleIO.readIntInRange("선택 > ", 0, 2);
            switch (choice) {
                case 1 -> {
                    int colChoice = ConsoleIO.readIntInRange(
                            "• 정렬 컬럼 선택 (1: 최신순, 2: 총 펀딩 금액순, 3: 달성률순, 4: 서포터 수순) : ", 1, 4);
                    int dirChoice = ConsoleIO.readIntInRange(
                            "• 정렬 방향 선택 (1: 내림차순 DESC, 2: 오름차순 ASC) : ", 1, 2);

                    currentSortType = switch (colChoice) {
                        case 1 -> AdminSortType.LATEST;
                        case 2 -> AdminSortType.TOTAL_AMOUNT;
                        case 3 -> AdminSortType.ACHIEVEMENT_RATE;
                        default -> AdminSortType.SUPPORT_COUNT;
                    };
                    ascending = (dirChoice == 2);
                }
                case 2 -> {
                    long projectId = ConsoleIO.readLong("• 상세 조회할 프로젝트 번호 입력 (0: 취소) : ");
                    if (projectId > 0L) {
                        showMakerAndSupportersForAdmin(projectId, approvedProjects);
                    }
                }
                case 0 -> {
                    return;
                }
            }
        }
    }

    private void sortApprovedProjects(
            List<ProjectQueryDTO> projects,
            AdminSortType sortType,
            boolean ascending) {
        Comparator<ProjectQueryDTO> primary = switch (sortType) {
            case LATEST -> Comparator.comparing(
                    ProjectQueryDTO::getStartDate,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case TOTAL_AMOUNT -> Comparator.comparingLong(
                    p -> p.getSoldPrice() != null ? p.getSoldPrice() : 0L);
            case ACHIEVEMENT_RATE -> Comparator.comparingDouble(
                    p -> p.getFundProgress() != null ? p.getFundProgress() : 0.0);
            case SUPPORT_COUNT -> Comparator.comparingLong(
                    p -> p.getSupporterCount() != null ? p.getSupporterCount() : 0L);
        };

        if (!ascending) {
            primary = primary.reversed();
        }
        // 보조 정렬 키: projectId DESC
        Comparator<ProjectQueryDTO> withTieBreaker = primary.thenComparing(
                Comparator.comparingLong(ProjectQueryDTO::getProjectId).reversed());

        projects.sort(withTieBreaker);
    }

    private void showMakerAndSupportersForAdmin(long projectId, List<ProjectQueryDTO> approvedProjects) {
        ProjectQueryDTO target = approvedProjects.stream()
                .filter(p -> p.getProjectId() != null && p.getProjectId() == projectId)
                .findFirst()
                .orElse(null);

        if (target == null) {
            ConsoleIO.printlnError("승인된 프로젝트 목록에 존재하지 않는 프로젝트 번호입니다.");
            return;
        }

        FundingStatusDTO status = fetchFundingStatusForAdmin(projectId);
        if (status == null) {
            return;
        }

        System.out.println();
        ConsoleIO.printDoubleLine();
        System.out.printf(" [프로젝트 #%d 개설자 및 후원자 상세 정보] %s%n",
                target.getProjectId(), target.getTitle());
        ConsoleIO.printDoubleLine();
        System.out.printf("• 개설자(메이커) 회원번호 : #%d%n", target.getUserId());
        System.out.printf("• 펀딩 상태 : %s | 총 펀딩 금액 : %s / 목표 금액 : %s (달성률: %.1f%%, 서포터: %d명)%n",
                target.getProjectFundingStatus() != null ? target.getProjectFundingStatus().name() : "-",
                ConsoleIO.formatWon(target.getSoldPrice()),
                ConsoleIO.formatWon(target.getGoal()),
                target.getFundProgress() != null ? target.getFundProgress() : 0.0,
                target.getSupporterCount() != null ? target.getSupporterCount() : 0L);

        System.out.println();
        System.out.println("---------------- [리워드별 신청 / 남은 수량] ----------------");
        List<RewardStatusDTO> rewards = status.getRewards();
        if (rewards == null || rewards.isEmpty()) {
            System.out.println(" 등록된 리워드가 없습니다.");
        } else {
            for (RewardStatusDTO rewardStatusDTO : rewards) {
                String stockInfo = rewardStatusDTO.isUnlimited() ? "무제한" : rewardStatusDTO.getStock() + "개";
                String remainInfo = rewardStatusDTO.isUnlimited() ? "무제한" : rewardStatusDTO.getRemainingQuantity() + "개";
                System.out.printf(" • [리워드 #%d] %s | 단가: %s | 제공수량: %s | 신청수량: %d개 | 남은수량: %s%n",
                        rewardStatusDTO.getRewardId(),
                        rewardStatusDTO.getName(),
                        ConsoleIO.formatWon(rewardStatusDTO.getPrice()),
                        stockInfo,
                        rewardStatusDTO.getAppliedQuantity() != null ? rewardStatusDTO.getAppliedQuantity() : 0L,
                        remainInfo);
            }
        }

        System.out.println();
        System.out.println("---------------- [후원자(서포터) 및 배송지 목록] ----------------");
        List<FundingSupporterDTO> supporters = status.getSupporters();
        if (supporters == null || supporters.isEmpty()) {
            System.out.println(" 아직 후원한 서포터가 없습니다.");
        } else {
            for (FundingSupporterDTO supporterDTO : supporters) {
                System.out.printf(" • [후원 #%d] 서포터: %s | 배송지: %s | 리워드: %s (%d개, %s) | 일시: %s%n",
                        supporterDTO.getFundId(),
                        supporterDTO.getName(),
                        supporterDTO.getAddress(),
                        supporterDTO.getRewardName(),
                        supporterDTO.getQuantity(),
                        ConsoleIO.formatWon(supporterDTO.getAmount()),
                        DateTimeUtil.formatDateTime(supporterDTO.getDate()));
            }
        }
        ConsoleIO.printDoubleLine();
    }

    // =========================================================================
    // 네트워크 요청 헬퍼 (패킷 0x18, 0x1B, 0x16/0x1C)
    // =========================================================================

    private List<ProjectQueryDTO> fetchPendingProjects() {
        RequestPendingProjectsPacket request = new RequestPendingProjectsPacket();
        try {
            Packet reply = connector.request(request);
            if (reply instanceof ResponsePendingProjectsPacket response) {
                return new ArrayList<>(response.getProjects());
            }
            printFailure(reply);
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다.");
        } catch (Exception e) {
            ConsoleIO.printlnError("승인 대기 목록 조회 중 오류가 발생했습니다: " + e.getMessage());
        }

        return null;
    }

    private List<ProjectQueryDTO> fetchAllProjects() {
        RequestAllProjectsPacket request = new RequestAllProjectsPacket();
        try {
            Packet reply = connector.request(request);
            if (reply instanceof ResponseAllProjectsPacket response) {
                return new ArrayList<>(response.getProjects());
            }
            printFailure(reply);
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다.");
        } catch (Exception e) {
            ConsoleIO.printlnError("전체 프로젝트 현황 조회 중 오류가 발생했습니다: " + e.getMessage());
        }
        return null;
    }

    private FundingStatusDTO fetchFundingStatusForAdmin(long projectId) {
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
            ConsoleIO.printlnError("개설자 및 후원자 현황 조회 중 오류가 발생했습니다: " + e.getMessage());
        }
        return null;
    }

    private boolean sendResultRequest(Packet request, String successMessage) {
        try {
            Packet reply = connector.request(request);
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