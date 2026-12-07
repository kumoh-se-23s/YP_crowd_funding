package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.session.ClientSession;
import ypfunding.client.util.ConsoleIO;
import ypfunding.client.util.ReplyPrinter;
import ypfunding.client.util.TextTable;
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
 * - [6] 승인 대기 프로젝트 목록 조회 및 승인 처리 (0x18, 0x19) -> 처리 후 대기 목록으로 복귀
 * - [7] 승인 대기 프로젝트 거절 및 거절 사유 작성 (0x1A) -> 처리 후 대기 목록으로 복귀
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
            ConsoleIO.clearScreen();
            ConsoleIO.printDoubleLine();
            System.out.printf(" [관리자 메인 메뉴] 로그인: %s (%s)%n",
                    ClientSession.getUserDto().getName(),
                    ClientSession.getUserType().getDisplayName());
            ConsoleIO.printDoubleLine();
            System.out.println(" 1. 승인 대기 프로젝트 심사 (승인 / 거절 및 사유 작성)");
            System.out.println(" 2. 승인된 프로젝트 전체 펀딩 현황 조회 및 정렬");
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
    // 1. 승인 대기 프로젝트 심사 [REQUEST 0x18, 0x19, 0x1A]
    // =========================================================================

    private void handlePendingProjectsReview() {
        while (true) {
            List<ProjectQueryDTO> pendingList = fetchPendingProjects();
            if (pendingList == null) {
                return;
            }
            pendingList.sort(Comparator.comparing(ProjectQueryDTO::getProjectId));

            ConsoleIO.clearScreen();
            ConsoleIO.printTitle("승인 대기 프로젝트 목록");
            if (pendingList.isEmpty()) {
                // 처음 들어왔을 때도, 심사를 마쳐 대기가 없어졌을 때도 엔터를 받고 메인으로 돌아간다
                System.out.println(" 현재 승인 대기 중인 프로젝트가 없습니다.");
                ConsoleIO.printDoubleLine();
                ConsoleIO.waitEnter();
                return;
            }

            TextTable table = new TextTable("번호", "ID", "메이커 ID", "제목", "카테고리", "목표 금액", "기간")
                    .alignRight(0, 1, 2, 5, 6);
            for (int i = 0; i < pendingList.size(); i++) {
                ProjectQueryDTO projectQueryDTO = pendingList.get(i);
                Category cat = projectQueryDTO.getCategoryName();
                table.addRow(i + 1,
                        "#" + projectQueryDTO.getProjectId(),
                        "#" + projectQueryDTO.getUserId(),
                        projectQueryDTO.getTitle(),
                        cat != null ? cat.getDisplayName() : "-",
                        ConsoleIO.formatWon(projectQueryDTO.getGoal()),
                        projectQueryDTO.getDuration() + "일");
            }
            table.print();
            ConsoleIO.printDoubleLine();

            int no = ConsoleIO.readIntInRange(
                    String.format("심사할 프로젝트 번호 입력 (1 ~ %d, 0: 뒤로가기) > ", pendingList.size()),
                    0, pendingList.size(),
                    String.format("승인 대기 목록의 번호(1 ~ %d)만 선택할 수 있습니다.", pendingList.size()));
            if (no == 0) {
                return;
            }
            reviewSinglePendingProject(pendingList.get(no - 1));
            // 승인·거절 후에도, 뒤로가기를 골라도 대기 목록을 다시 보여준다
        }
    }

    /**
     * 선택한 승인 대기 프로젝트 1건에 대해 상세 확인, 승인, 거절을 수행한다.
     * 승인 또는 거절이 끝나면 대기 목록으로 돌아간다.
     */
    private void reviewSinglePendingProject(ProjectQueryDTO project) {
        long projectId = project.getProjectId();
        while (true) {
            System.out.println();
            System.out.printf(" [심사: #%d %s]%n", projectId, project.getTitle());
            System.out.println(" 1. 프로젝트 상세 및 리워드 확인");
            System.out.println(" 2. 프로젝트 승인");
            System.out.println(" 3. 프로젝트 거절 (거절 사유 입력)");
            System.out.println(" 0. 뒤로가기");

            int choice = ConsoleIO.readIntInRange("선택 > ", 0, 3);
            switch (choice) {
                case 1 -> projectDetailCliView.showProjectDetail(projectId); // 상세 화면을 띄운 채로 아래에 심사 메뉴를 다시 보여준다
                case 2 -> {
                    RequestProjectApprovePacket request = new RequestProjectApprovePacket();
                    request.setProjectId(projectId);
                    if (sendResultRequest(request,
                            String.format("'%s' 프로젝트가 승인되었습니다.", project.getTitle()))) {
                        return;
                    }
                }
                case 3 -> {
                    String reason = ConsoleIO.readNonBlankString("· 거절 사유 입력 : ");
                    RequestProjectRejectPacket request = new RequestProjectRejectPacket();
                    request.setProjectId(projectId);
                    request.setReason(reason);
                    if (sendResultRequest(request,
                            String.format("'%s' 프로젝트가 거절되었으며 사유가 저장되었습니다.", project.getTitle()))) {
                        return;
                    }
                }
                case 0 -> {
                    return;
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

            String sortHeader = currentSortType.getDisplayName() + " " + (ascending ? "오름차순" : "내림차순");

            ConsoleIO.clearScreen();
            ConsoleIO.printTitle("관리자 펀딩 현황 (현재 정렬: " + sortHeader + ")");

            if (approvedProjects.isEmpty()) {
                System.out.println(" 승인된 프로젝트가 없습니다.");
            } else {
                TextTable table = new TextTable("번호", "ID", "제목", "상태", "총 펀딩 금액", "목표 금액", "달성률", "서포터 수", "시작일")
                        .alignRight(0, 1, 4, 5, 6, 7);
                for (int i = 0; i < approvedProjects.size(); i++) {
                    ProjectQueryDTO projectQueryDTO = approvedProjects.get(i);
                    double progress = projectQueryDTO.getFundProgress() != null ? projectQueryDTO.getFundProgress() : 0.0;
                    long supporters = projectQueryDTO.getSupporterCount() != null ? projectQueryDTO.getSupporterCount() : 0L;
                    table.addRow(i + 1,
                            "#" + projectQueryDTO.getProjectId(),
                            projectQueryDTO.getTitle(),
                            fundingStatusText(projectQueryDTO),
                            ConsoleIO.formatWon(projectQueryDTO.getSoldPrice()),
                            ConsoleIO.formatWon(projectQueryDTO.getGoal()),
                            String.format("%.1f%%", progress),
                            supporters + "명",
                            DateTimeUtil.formatDate(projectQueryDTO.getStartDate()));
                }
                table.print();
            }
            ConsoleIO.printDoubleLine();
            System.out.println(" [하위 메뉴]");
            System.out.println(" 1. 정렬 기준 변경 (총 펀딩 금액순 / 달성률순 / 서포터 수순 / 최신순, 오름·내림차순)");
            System.out.println(" 2. 프로젝트 개설자 및 후원자 정보 조회");
            System.out.println(" 0. 뒤로가기");

            int choice = ConsoleIO.readIntInRange("선택 > ", 0, 2);
            switch (choice) {
                case 1 -> {
                    int colChoice = ConsoleIO.readIntInRange(
                            "· 정렬 기준 선택 (1: 최신순, 2: 총 펀딩 금액순, 3: 달성률순, 4: 서포터 수순) : ", 1, 4);
                    int dirChoice = ConsoleIO.readIntInRange(
                            "· 정렬 방향 선택 (1: 내림차순, 2: 오름차순) : ", 1, 2);

                    currentSortType = switch (colChoice) {
                        case 1 -> AdminSortType.LATEST;
                        case 2 -> AdminSortType.TOTAL_AMOUNT;
                        case 3 -> AdminSortType.ACHIEVEMENT_RATE;
                        default -> AdminSortType.SUPPORT_COUNT;
                    };
                    ascending = (dirChoice == 2);
                }
                case 2 -> {
                    if (approvedProjects.isEmpty()) {
                        ConsoleIO.printlnError("조회할 승인된 프로젝트가 없습니다.");
                        continue;
                    }
                    int no = ConsoleIO.readIntInRange(
                            String.format("· 조회할 프로젝트 번호 입력 (1 ~ %d, 0: 취소) : ", approvedProjects.size()),
                            0, approvedProjects.size(),
                            String.format("승인된 프로젝트 목록의 번호(1 ~ %d)만 선택할 수 있습니다.", approvedProjects.size()));
                    if (no > 0) {
                        showMakerAndSupportersForAdmin(approvedProjects.get(no - 1));
                    }
                }
                case 0 -> {
                    return;
                }
            }
        }
    }

    // 펀딩 상태 한글 표기
    private static String fundingStatusText(ProjectQueryDTO project) {
        return project.getProjectFundingStatus() != null ? project.getProjectFundingStatus().getDisplayName() : "-";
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

    private void showMakerAndSupportersForAdmin(ProjectQueryDTO target) {
        FundingStatusDTO status = fetchFundingStatusForAdmin(target.getProjectId());
        if (status == null) {
            return;
        }

        ConsoleIO.clearScreen();
        ConsoleIO.printDoubleLine();
        System.out.printf(" [프로젝트 #%d 개설자 및 후원자 정보] %s%n",
                target.getProjectId(), target.getTitle());
        ConsoleIO.printDoubleLine();
        System.out.println("· 개설자(메이커) : " + makerText(status, target));
        System.out.printf("· 펀딩 상태 : %s | 총 펀딩 금액 : %s / 목표 금액 : %s (달성률: %.1f%%, 서포터: %d명)%n",
                fundingStatusText(target),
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
        System.out.println("---------------- [후원자 및 배송지 목록] ----------------");
        List<FundingSupporterDTO> supporters = status.getSupporters();
        if (supporters == null || supporters.isEmpty()) {
            System.out.println(" 아직 후원한 서포터가 없습니다.");
        } else {
            TextTable table = new TextTable("번호", "서포터", "배송지", "리워드", "수량", "금액", "일시")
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

    // "이름 (아이디)". 서버가 이름을 주지 않았으면 회원 번호로 대신 표시
    private static String makerText(FundingStatusDTO status, ProjectQueryDTO target) {
        if (status.getMakerName() == null) {
            return "회원 #" + target.getUserId();
        }
        return status.getMakerName() + (status.getMakerLoginId() != null ? " (" + status.getMakerLoginId() + ")" : "");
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
            ReplyPrinter.printFailure(reply);
        } catch (TimeoutException e) {
            ReplyPrinter.printTimeout();
        } catch (Exception e) {
            ReplyPrinter.printError("승인 대기 목록 조회", e);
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
            ReplyPrinter.printFailure(reply);
        } catch (TimeoutException e) {
            ReplyPrinter.printTimeout();
        } catch (Exception e) {
            ReplyPrinter.printError("전체 프로젝트 현황 조회", e);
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
            ReplyPrinter.printFailure(reply);
        } catch (TimeoutException e) {
            ReplyPrinter.printTimeout();
        } catch (Exception e) {
            ReplyPrinter.printError("개설자 및 후원자 현황 조회", e);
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
