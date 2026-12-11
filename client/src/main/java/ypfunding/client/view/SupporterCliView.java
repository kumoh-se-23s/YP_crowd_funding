package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.session.ClientSession;
import ypfunding.client.util.ConsoleIO;
import ypfunding.client.util.ReplyPrinter;
import ypfunding.client.util.TextTable;
import ypfunding.common.constant.DomainRules;
import ypfunding.common.dto.FundQueryDTO;
import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.request.RequestFundCancelPacket;
import ypfunding.common.protocol.packets.request.RequestMyFundsPacket;
import ypfunding.common.protocol.packets.request.RequestProjectFilterPacket;
import ypfunding.common.protocol.packets.request.RequestProjectListPacket;
import ypfunding.common.protocol.packets.request.RequestProjectSearchPacket;
import ypfunding.common.protocol.packets.request.RequestReviewWritePacket;
import ypfunding.common.protocol.packets.response.ResponseMyFundsPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectFilterPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectListPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectSearchPacket;
import ypfunding.common.protocol.packets.result.ResultSuccessPacket;
import ypfunding.common.type.Category;
import ypfunding.common.type.ProjectFundingStatus;
import ypfunding.common.type.SupporterSortType;
import ypfunding.common.util.DateTimeUtil;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;

/**
 * 서포터 메인 메뉴 화면 (D 담당)
 * - 전체 프로젝트 보기
 * - 프로젝트 검색·필터 및 정렬
 * - 마이페이지: 내 후원 내역 조회 및 진행 중 후원 취소 / 마감·성공 프로젝트 리뷰 및 별점 등록 / 개인정보 수정
 */
public class SupporterCliView {

    private final ClientNetworkConnector connector;
    private final AuthCliView authCliView;
    private final ProjectDetailCliView projectDetailCliView;

    public SupporterCliView(ClientNetworkConnector connector,
                            AuthCliView authCliView,
                            ProjectDetailCliView projectDetailCliView) {
        this.connector = connector;
        this.authCliView = authCliView;
        this.projectDetailCliView = projectDetailCliView;
    }

    // 서포터 메인 메뉴. 로그아웃할 때까지 반복
    public void showMainMenu() {
        while (ClientSession.isLoggedIn()) {
            ConsoleIO.clearScreen();
            ConsoleIO.printDoubleLine();
            System.out.printf(" [서포터 메인 메뉴] 로그인: %s (%s)%n",
                    ClientSession.getUserDto().getName(),
                    ClientSession.getUserType().getDisplayName());
            ConsoleIO.printDoubleLine();
            System.out.println(" 1. 전체 프로젝트 보기 (기본 목록)");
            System.out.println(" 2. 프로젝트 검색·필터 및 정렬 (키워드/카테고리/진행·마감)");
            System.out.println(" 3. 마이페이지");
            System.out.println(" 0. 로그아웃");
            ConsoleIO.printSingleLine();

            int choice = ConsoleIO.readIntInRange("선택 > ", 0, 3);
            switch (choice) {
                case 1 -> showAllProjects();
                case 2 -> searchProjects();
                case 3 -> showMyPage();
                case 0 -> {
                    authCliView.logout();
                    return;
                }
            }
        }
    }

    // 마이페이지 하위 메뉴
    private void showMyPage() {
        while (true) {
            ConsoleIO.clearScreen();
            ConsoleIO.printTitle("마이페이지");
            System.out.println(" 1. 내 후원 내역 조회 및 후원 취소");
            System.out.println(" 2. 마감 성공 프로젝트 리뷰 및 별점 등록");
            System.out.println(" 3. 개인정보 및 비밀번호 수정");
            System.out.println(" 0. 뒤로가기");
            ConsoleIO.printSingleLine();

            int choice = ConsoleIO.readIntInRange("선택 > ", 0, 3);
            switch (choice) {
                case 1 -> showMyFunds();
                case 2 -> writeReview();
                case 3 -> authCliView.showProfileUpdateMenu();
                case 0 -> {
                    return;
                }
            }
        }
    }

    // =========================================================================
    // 1. 전체 프로젝트 보기
    // =========================================================================

    private void showAllProjects() {
        while (true) {
            Packet reply = send(new RequestProjectListPacket());
            if (!(reply instanceof ResponseProjectListPacket response)) {
                ReplyPrinter.printFailure(reply);
                return;
            }
            List<ProjectQueryDTO> projects = nullToEmpty(response.getProjects());
            printProjectTable("전체 프로젝트 (최신순)", projects);
            if (!openDetail(projects)) {
                return;
            }
            // 상세 화면에서 돌아오면 최신 상태로 목록을 다시 보여준다
        }
    }

    // =========================================================================
    // 2. 프로젝트 검색·필터 및 정렬
    // =========================================================================

    // 명세서: 0x06 프로젝트명 검색(진행 중만)과 0x07 카테고리·진행 상태 조회가 서로 다른 기능이라 하위 메뉴로 나눈다
    private void searchProjects() {
        ConsoleIO.clearScreen();
        ConsoleIO.printTitle("프로젝트 검색·필터");
        System.out.println(" 1. 프로젝트명으로 검색 (진행 중인 프로젝트)");
        System.out.println(" 2. 카테고리·진행 상태로 보기");
        System.out.println(" 0. 뒤로가기");
        ConsoleIO.printSingleLine();
        int choice = ConsoleIO.readIntInRange("선택 > ", 0, 2);
        switch (choice) {
            case 1 -> searchByName();
            case 2 -> filterByCategory();
            default -> {
            }
        }
    }

    // 0x06 PROJECT_SEARCH: 진행 중인 프로젝트를 이름으로 찾는다
    private void searchByName() {
        String keyword = ConsoleIO.readLine("· 프로젝트명 (전체는 엔터) : ");
        SupporterSortType sortType = selectSortType();
        boolean ascending = selectAscending(sortType);

        RequestProjectSearchPacket request = new RequestProjectSearchPacket();
        request.setProjectName(keyword.isBlank() ? null : keyword);
        request.setSortType(sortType);
        request.setAscending(ascending);

        String title = String.format("이름 검색: %s / 진행 중 / %s",
                keyword.isBlank() ? "전체" : "\"" + keyword + "\"", sortText(sortType, ascending));

        while (true) {
            Packet reply = send(request);
            if (!(reply instanceof ResponseProjectSearchPacket response)) {
                ReplyPrinter.printFailure(reply);
                return;
            }
            List<ProjectQueryDTO> projects = nullToEmpty(response.getProjects());
            printProjectTable(title, projects);
            if (!openDetail(projects)) {
                return;
            }
        }
    }

    // 0x07 PROJECT_FILTER: 카테고리와 진행 상태(전체 / 진행 중 / 마감)로 거른다
    private void filterByCategory() {
        Category category = selectCategoryOrAll();
        ProgressFilter progress = selectProgress();
        SupporterSortType sortType = selectSortType();
        boolean ascending = selectAscending(sortType);

        RequestProjectFilterPacket request = new RequestProjectFilterPacket();
        request.setCategory(category);                 // null = 전체 카테고리
        request.setOngoing(progress.ongoing);          // true = 진행 중, false = 마감, null = 전체
        request.setSortType(sortType);
        request.setAscending(ascending);

        String title = String.format("카테고리·상태: %s / %s / %s",
                category == null ? "전체 카테고리" : category.getDisplayName(),
                progress.label, sortText(sortType, ascending));

        while (true) {
            Packet reply = send(request);
            if (!(reply instanceof ResponseProjectFilterPacket response)) {
                ReplyPrinter.printFailure(reply);
                return;
            }
            List<ProjectQueryDTO> projects = nullToEmpty(response.getProjects());
            printProjectTable(title, projects);
            if (!openDetail(projects)) {
                return;
            }
        }
    }

    // 최신순은 방향을 묻지 않는다
    private boolean selectAscending(SupporterSortType sortType) {
        if (sortType == SupporterSortType.LATEST) {
            return false;
        }
        return ConsoleIO.readIntInRange("· 정렬 방향 (1: 내림차순, 2: 오름차순) : ", 1, 2) == 2;
    }

    private static String sortText(SupporterSortType sortType, boolean ascending) {
        return sortType.getDisplayName()
                + (sortType == SupporterSortType.LATEST ? "" : (ascending ? " 오름차순" : " 내림차순"));
    }

    private Category selectCategoryOrAll() {
        Category[] categories = Category.values();
        ConsoleIO.printCategories();
        int choice = ConsoleIO.readIntInRange(
                "· 카테고리 번호 (0: 전체, 1~" + categories.length + ") : ", 0, categories.length);
        return choice == 0 ? null : categories[choice - 1];
    }

    private ProgressFilter selectProgress() {
        int choice = ConsoleIO.readIntInRange("· 진행 상태 (0: 전체, 1: 진행 중, 2: 마감) : ", 0, 2);
        return switch (choice) {
            case 1 -> ProgressFilter.ONGOING;
            case 2 -> ProgressFilter.ENDED;
            default -> ProgressFilter.ALL;
        };
    }

    private SupporterSortType selectSortType() {
        int choice = ConsoleIO.readIntInRange(
                "· 정렬 기준 (1: 최신순, 2: 모집금액순, 3: 마감임박순, 4: 좋아요순) : ", 1, 4);
        return switch (choice) {
            case 2 -> SupporterSortType.AMOUNT;
            case 3 -> SupporterSortType.ENDSOON;
            case 4 -> SupporterSortType.LIKES;
            default -> SupporterSortType.LATEST;
        };
    }

    // 진행 상태 필터: 서버에는 ongoing 값(true / false / null=전체)으로 보낸다
    private enum ProgressFilter {
        ALL(null, "전체"),
        ONGOING(true, "진행 중"),
        ENDED(false, "마감");

        private final Boolean ongoing;
        private final String label;

        ProgressFilter(Boolean ongoing, String label) {
            this.ongoing = ongoing;
            this.label = label;
        }
    }

    // =========================================================================
    // 프로젝트 목록 공통 (표 출력 + 상세 진입)
    // =========================================================================

    private void printProjectTable(String title, List<ProjectQueryDTO> projects) {
        ConsoleIO.clearScreen();
        ConsoleIO.printTitle(title);
        if (projects.isEmpty()) {
            System.out.println(" 조건에 맞는 프로젝트가 없습니다.");
            ConsoleIO.printDoubleLine();
            return;
        }
        // 번호 칸은 화면용 목록 번호(1부터). 실제 프로젝트 번호(projectId)는 openDetail 안에서만 연결한다
        TextTable table = new TextTable("번호", "제목", "카테고리", "상태", "목표 금액", "모집 금액", "달성률", "좋아요", "마감")
                .alignRight(0, 4, 5, 6, 7);
        LocalDateTime now = DateTimeUtil.now();
        for (int i = 0; i < projects.size(); i++) {
            ProjectQueryDTO p = projects.get(i);
            table.addRow(i + 1,
                    p.getTitle(),
                    p.getCategoryName() != null ? p.getCategoryName().getDisplayName() : "-",
                    statusText(p.getProjectFundingStatus()),
                    ConsoleIO.formatWon(p.getGoal()),
                    ConsoleIO.formatWon(p.getSoldPrice()),
                    percentText(p.getFundProgress()),
                    p.getLikeCount() == null ? 0L : p.getLikeCount(),
                    deadlineText(p.getProjectFundingStatus(), p.getEndDate(), now));
        }
        table.print();
        ConsoleIO.printDoubleLine();
    }

    /**
     * 목록 번호를 받아 상세 화면을 연다. 화면 번호 → 실제 프로젝트 번호(projectId)는 여기서만 바꾼다.
     * 목록이 비어 있으면 엔터를 받은 뒤 돌아간다.
     *
     * @return 상세를 보고 돌아왔으면 true(목록을 다시 보여줌), 0(뒤로가기)이면 false
     */
    private boolean openDetail(List<ProjectQueryDTO> projects) {
        if (projects.isEmpty()) {
            ConsoleIO.waitEnter();
            return false;
        }
        int no = ConsoleIO.readIntInRange(
                String.format("상세 보기할 프로젝트 번호 입력 (1 ~ %d, 0: 뒤로가기) > ", projects.size()),
                0, projects.size(),
                String.format("목록의 번호(1 ~ %d)만 선택할 수 있습니다.", projects.size()));
        if (no == 0) {
            return false;
        }
        projectDetailCliView.showProjectDetail(projects.get(no - 1).getProjectId());
        return true;
    }

    // fundProgress는 서버에서 % 값으로 온다
    private static String percentText(Double percent) {
        return String.format(Locale.ROOT, "%.1f%%", percent == null ? 0.0 : percent);
    }

    private static String statusText(ProjectFundingStatus status) {
        if (status == null) {
            return "-";
        }
        return switch (status) {
            case ONGOING -> "진행 중";
            case SUCCESS -> "마감·성공";
            case FAILED -> "마감·실패";
        };
    }

    private static String deadlineText(ProjectFundingStatus status, LocalDateTime endDate, LocalDateTime now) {
        if (status != ProjectFundingStatus.ONGOING || endDate == null) {
            return "마감";
        }
        long days = Duration.between(now.toLocalDate().atStartOfDay(),
                endDate.toLocalDate().atStartOfDay()).toDays();
        return days <= 0 ? "D-DAY" : "D-" + days;
    }

    // =========================================================================
    // 마이페이지 1. 내 후원 내역 조회 및 후원 취소
    // =========================================================================

    private void showMyFunds() {
        while (true) {
            List<FundQueryDTO> funds = requestMyFunds();
            if (funds == null) {
                return;
            }
            printFundTable(funds);
            if (funds.isEmpty()) {
                ConsoleIO.waitEnter();
                return;
            }

            System.out.println(" 1. 진행 중인 후원 취소하기");
            System.out.println(" 0. 뒤로가기");
            int choice = ConsoleIO.readIntInRange("선택 > ", 0, 1);
            if (choice == 0) {
                return;
            }
            cancelFund(funds);
            // 취소 후 갱신된 내역을 다시 보여준다
        }
    }

    // 내 후원 내역을 받아온다. 실패하면 메시지를 출력하고 null
    private List<FundQueryDTO> requestMyFunds() {
        Packet reply = send(new RequestMyFundsPacket());
        if (reply instanceof ResponseMyFundsPacket response) {
            return nullToEmpty(response.getFunds());
        }
        ReplyPrinter.printFailure(reply);
        return null;
    }

    private void printFundTable(List<FundQueryDTO> funds) {
        ConsoleIO.clearScreen();
        ConsoleIO.printTitle("내 후원 내역");
        if (funds.isEmpty()) {
            System.out.println(" 후원 내역이 없습니다.");
            ConsoleIO.printDoubleLine();
            return;
        }
        TextTable table = new TextTable("번호", "프로젝트", "리워드", "수량", "금액", "후원일", "상태", "리뷰", "취소 사유")
                .alignRight(0, 3, 4);
        for (int i = 0; i < funds.size(); i++) {
            FundQueryDTO f = funds.get(i);
            table.addRow(i + 1,
                    f.getProjectTitle(),
                    f.getRewardName(),
                    (f.getQuantity() != null ? f.getQuantity() : 0L) + "개",
                    ConsoleIO.formatWon(f.getAmount()),
                    DateTimeUtil.formatDate(f.getDate()),
                    fundStatusText(f),
                    reviewText(f),
                    f.isCanceled() && f.getCancelReason() != null ? f.getCancelReason() : "-");
        }
        table.print();
        ConsoleIO.printSingleLine();
    }

    private void cancelFund(List<FundQueryDTO> funds) {
        FundQueryDTO target = selectFund(funds, "· 취소할 후원 번호 입력 (진행 중인 후원만, 0: 뒤로가기) : ",
                SupporterCliView::isCancelable, "진행 중인 후원만 취소할 수 있습니다.");
        if (target == null) {
            return;
        }
        System.out.printf("  -> [%s] %s %d개 (%s)%n",
                target.getProjectTitle(), target.getRewardName(),
                target.getQuantity(), ConsoleIO.formatWon(target.getAmount()));

        String reason = ConsoleIO.readNonBlankString("· 취소 사유 입력 (필수) : ");
        if (!ConsoleIO.readYesNo("· 정말 취소하시겠습니까? (y/n) : ")) {
            ConsoleIO.printlnCancel("요청을 취소했습니다.");
            return;
        }

        RequestFundCancelPacket request = new RequestFundCancelPacket();
        request.setFundId(target.getFundId());
        request.setContent(reason);           // 명세서: 취소 사유 필드 이름은 content

        Packet reply = send(request);
        if (reply instanceof ResultSuccessPacket) {
            ConsoleIO.printlnSuccess("후원이 취소되었습니다. 취소 내역에 기록되었습니다.");
            return;
        }
        ReplyPrinter.printFailure(reply);
    }

    private static boolean isCancelable(FundQueryDTO f) {
        return !f.isCanceled() && f.getStatus() == ProjectFundingStatus.ONGOING;
    }

    private static String fundStatusText(FundQueryDTO f) {
        return f.isCanceled() ? "취소됨" : statusText(f.getStatus());
    }

    // 리뷰 여부는 마감·성공 건만 표시
    private static String reviewText(FundQueryDTO f) {
        if (f.isCanceled() || f.getStatus() != ProjectFundingStatus.SUCCESS) {
            return "-";
        }
        return f.isReviewed() ? "작성" : "미작성";
    }

    // =========================================================================
    // 마이페이지 2. 리뷰 및 별점 등록
    // =========================================================================

    private void writeReview() {
        List<FundQueryDTO> funds = requestMyFunds();
        if (funds == null) {
            return;
        }
        List<FundQueryDTO> reviewable = new ArrayList<>();
        for (FundQueryDTO f : funds) {
            if (isReviewable(f)) {
                reviewable.add(f);
            }
        }

        ConsoleIO.clearScreen();
        ConsoleIO.printTitle("리뷰 작성 가능한 후원");
        if (reviewable.isEmpty()) {
            System.out.println(" 리뷰를 작성할 수 있는 후원이 없습니다. (마감·성공 프로젝트의 후원만 작성 가능)");
            ConsoleIO.printDoubleLine();
            ConsoleIO.waitEnter();
            return;
        }
        TextTable table = new TextTable("번호", "프로젝트", "리워드", "수량", "후원일").alignRight(0, 3);
        for (int i = 0; i < reviewable.size(); i++) {
            FundQueryDTO f = reviewable.get(i);
            table.addRow(i + 1, f.getProjectTitle(), f.getRewardName(),
                    (f.getQuantity() != null ? f.getQuantity() : 0L) + "개",
                    DateTimeUtil.formatDate(f.getDate()));
        }
        table.print();
        ConsoleIO.printDoubleLine();

        // 이 목록은 이미 리뷰 가능한 건만 있으므로 조건 검사는 항상 통과
        FundQueryDTO target = selectFund(reviewable, "· 리뷰를 작성할 후원 번호 입력 (0: 뒤로가기) : ",
                f -> true, "");
        if (target == null) {
            return;
        }

        int star = ConsoleIO.readIntInRange(
                String.format("· 별점 입력 (%d~%d) : ", DomainRules.MIN_STAR, DomainRules.MAX_STAR),
                DomainRules.MIN_STAR, DomainRules.MAX_STAR);
        String content = ConsoleIO.readLine("· 리뷰 내용 (선택, 생략하려면 엔터) : ");

        RequestReviewWritePacket request = new RequestReviewWritePacket();
        request.setFundId(target.getFundId());
        request.setStar(star);
        request.setContent(content.isBlank() ? null : content);

        Packet reply = send(request);
        if (reply instanceof ResultSuccessPacket) {
            ConsoleIO.printlnSuccess("리뷰가 등록되었습니다. (★" + star + ")");
            return;
        }
        ReplyPrinter.printFailure(reply);
    }

    private static boolean isReviewable(FundQueryDTO f) {
        return !f.isCanceled() && f.getStatus() == ProjectFundingStatus.SUCCESS && !f.isReviewed();
    }

    // =========================================================================
    // 공통
    // =========================================================================

    /**
     * 화면용 목록 번호로 후원을 고른다. 실제 후원 번호(fundId)는 화면 안에서만 연결한다.
     *
     * @return 고른 후원, 0이면 null
     */
    private FundQueryDTO selectFund(List<FundQueryDTO> funds, String prompt,
                                    Predicate<FundQueryDTO> allowed, String notAllowedMessage) {
        while (true) {
            int no = ConsoleIO.readIntInRange(prompt, 0, funds.size(),
                    String.format("목록의 번호(1 ~ %d)만 선택할 수 있습니다.", funds.size()));
            if (no == 0) {
                return null;
            }
            FundQueryDTO f = funds.get(no - 1);
            if (allowed.test(f)) {
                return f;
            }
            ConsoleIO.printlnError(notAllowedMessage);
        }
    }

    // 요청을 보내고 답을 기다린다. 시간 초과면 null
    private Packet send(Packet request) {
        try {
            return connector.request(request);
        } catch (TimeoutException e) {
            return null;
        }
    }

    private static <T> List<T> nullToEmpty(List<T> list) {
        return list != null ? list : Collections.emptyList();
    }
}
