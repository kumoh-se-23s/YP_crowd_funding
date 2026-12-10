package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.session.ClientSession;
import ypfunding.client.util.ConsoleIO;
import ypfunding.client.util.ReplyPrinter;
import ypfunding.client.util.TextTable;
import ypfunding.common.constant.DomainRules;
import ypfunding.common.dto.ImageDTO;
import ypfunding.common.dto.ProjectDTO;
import ypfunding.common.dto.ProjectDetailDTO;
import ypfunding.common.dto.ReviewDTO;
import ypfunding.common.dto.RewardDTO;
import ypfunding.common.dto.RewardStatusDTO;
import ypfunding.common.protocol.ImageTransfer;
import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.SequentialPacketResolver;
import ypfunding.common.protocol.packets.request.RequestProjectDetailPacket;
import ypfunding.common.protocol.packets.request.RequestRewardImagePacket;
import ypfunding.common.protocol.packets.request.RequestRewardListPacket;
import ypfunding.common.protocol.packets.response.ResponseImageChunkPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectDetailPacket;
import ypfunding.common.protocol.packets.response.ResponseRewardListPacket;
import ypfunding.common.type.ApprovalStatus;
import ypfunding.common.type.Category;
import ypfunding.common.type.UserType;
import ypfunding.common.util.DateTimeUtil;
import ypfunding.common.util.FileUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * 메이커·서포터·관리자 공통으로 호출되는 프로젝트 상세 보기 화면
 * - [B 구현]: 프로젝트 상세 정보(제공시기=종료일), 리워드 목록, 최신순 리뷰 출력 + 리워드 대표 이미지 다른 로컬 디렉토리 다운로드
 * - [D 연동]: 서포터(SUPPORTER)에게만 2·3번 메뉴를 노출하고 SupporterActionView 메서드를 호출
 */
public class ProjectDetailCliView {

    /**
     * 같은 클라이언트 세션에서 메이커가 이미지를 업로드할 때 사용한 원본 디렉토리를 기억해 두어,
     * 다운로드 시 사용자가 엔터를 쳐도 원본 디렉토리와 다른지 비교할 수 있게 돕는 보조 캐시.
     */
    private static Path lastUploadedSourceDir;

    // 다운로드 저장 폴더: 클라이언트 실행 위치 아래 images 고정 (원본 이미지 위치와 분리)
    private static final Path DOWNLOAD_DIR = Path.of("images").toAbsolutePath().normalize();

    private final ClientNetworkConnector connector;
    private final SupporterActionView supporterActionView;

    public ProjectDetailCliView(ClientNetworkConnector connector) {
        this.connector = connector;
        this.supporterActionView = new SupporterActionView(connector);
    }

    /**
     * 메이커가 대표 이미지를 업로드할 때 사용한 원본 디렉토리를 기록
     *
     * @param sourceDir 원본 이미지가 위치한 디렉토리 경로
     */
    public static void recordUploadedSourceDir(Path sourceDir) {
        if (sourceDir != null) {
            lastUploadedSourceDir = sourceDir.toAbsolutePath().normalize();
        }
    }

    /**
     * 특정 프로젝트의 상세 정보, 리워드 목록, 최신순 리뷰를 출력하고 상세 작업 메뉴를 제공
     *
     * @param projectId 조회할 프로젝트 ID
     */
    public void showProjectDetail(long projectId) {
        if (!ClientSession.isLoggedIn()) {
            ConsoleIO.printlnError("로그인이 필요합니다.");
            return;
        }

        boolean isSupporter = (ClientSession.getUserType() == UserType.SUPPORTER);

        while (true) {
            ProjectDetailDTO detail = fetchProjectDetail(projectId);
            if (detail == null || detail.getProject() == null) {
                return;
            }
            Map<Long, RewardStatusDTO> statuses = fetchRewardStatuses(projectId);
            List<RewardDTO> rewards = detail.getRewards() != null ? detail.getRewards() : Collections.emptyList();

            ConsoleIO.clearScreen();
            printProjectDetailContent(detail, rewards, statuses, isSupporter);

            System.out.println(" [상세 작업 메뉴]");
            System.out.println(" 1. 리워드 대표 이미지 다운로드");
            if (isSupporter) {
                System.out.println(" 2. 리워드 후원 신청");
                System.out.println(" 3. 좋아요 등록 / 취소");
            }
            System.out.println(" 0. 이전 화면으로 돌아가기");
            ConsoleIO.printSingleLine();

            int maxChoice = isSupporter ? 3 : 1;
            int choice = ConsoleIO.readIntInRange("선택 > ", 0, maxChoice);
            switch (choice) {
                case 1 -> handleDownloadRewardImage(detail, rewards);
                case 2 -> {
                    if (isEnded(detail.getProject())) {
                        ConsoleIO.printlnError("마감된 프로젝트에는 후원할 수 없습니다.");
                    } else {
                        supporterActionView.applyFund(rewards, statuses);
                    }
                }
                case 3 -> {
                    if (isEnded(detail.getProject())) {
                        ConsoleIO.printlnError("마감된 프로젝트는 좋아요를 변경할 수 없습니다.");
                    } else {
                        supporterActionView.toggleLike(projectId);
                    }
                }
                case 0 -> {
                    return;
                }
            }
            // 작업이 끝나면 최신 정보로 상세 화면을 다시 보여준다
        }
    }

    // 승인된 프로젝트의 종료 시각이 지났는지 (서버 판단 기준과 같음: 종료 정각부터 마감)
    private static boolean isEnded(ProjectDTO project) {
        return project.getApprovalStatus() == ApprovalStatus.APPROVED
                && project.getEndDate() != null
                && !DateTimeUtil.now().isBefore(project.getEndDate());
    }

    private void printProjectDetailContent(ProjectDetailDTO detail, List<RewardDTO> rewards,
                                           Map<Long, RewardStatusDTO> statuses, boolean isSupporter) {
        ProjectDTO projectDTO = detail.getProject();
        Category category = detail.getCategoryName();
        String categoryText = (category != null) ? category.getDisplayName() : "미지정";

        String periodText = (projectDTO.getStartDate() != null && projectDTO.getEndDate() != null)
                ? String.format("%s ~ %s (%d일)",
                DateTimeUtil.formatDate(projectDTO.getStartDate()),
                DateTimeUtil.formatDate(projectDTO.getEndDate()),
                projectDTO.getDuration())
                : String.format("승인 대기 중 (펀딩 기간: %d일)", projectDTO.getDuration());

        String deliveryDateText = (detail.getRewardDeliveryDate() != null)
                ? DateTimeUtil.formatDate(detail.getRewardDeliveryDate()) + " (펀딩 종료일)"
                : "펀딩 종료일 (승인 후 확정)";

        // 서포터: 누른 상태면 ♥, 안 누른 상태면 ♡ + (좋아요 수). 메이커·관리자는 수만 표시
        String likeText = isSupporter
                ? (detail.isLiked() ? "♥" : "♡") + " (" + detail.getLikeCount() + ")"
                : detail.getLikeCount() + "명";

        ConsoleIO.printDoubleLine();
        System.out.printf(" [프로젝트 상세 보기] (#%d)%n", projectDTO.getProjectId());
        ConsoleIO.printDoubleLine();
        System.out.println("· 프로젝트명       : " + projectDTO.getTitle());
        System.out.println("· 카테고리         : " + categoryText);
        System.out.println("· 설명             : " + projectDTO.getDescription());
        System.out.println("· 목표 금액        : " + ConsoleIO.formatWon(projectDTO.getGoal()));
        System.out.println("· 펀딩 기간        : " + periodText);
        System.out.println("· 리워드 제공 시기 : " + deliveryDateText);
        System.out.println("· 좋아요           : " + likeText);
        if (!isSupporter) {
            System.out.println("· 승인 상태        : " + projectDTO.getApprovalStatus().getDisplayName());
        }
        System.out.println();
        System.out.println("---------------- [리워드 목록] ----------------");
        List<Long> imageRewardIds = detail.getRewardIdsWithImage() != null
                ? detail.getRewardIdsWithImage()
                : Collections.emptyList();

        if (rewards.isEmpty()) {
            System.out.println(" 등록된 리워드가 없습니다.");
        } else {
            TextTable table = new TextTable("번호", "리워드", "가격", "남은 수량", "대표 이미지", "제공 내용")
                    .alignRight(0, 2, 3);
            for (int i = 0; i < rewards.size(); i++) {
                RewardDTO reward = rewards.get(i);
                table.addRow(i + 1,
                        reward.getName(),
                        ConsoleIO.formatWon(reward.getPrice()),
                        remainingText(reward, statuses.get(reward.getRewardId())),
                        imageRewardIds.contains(reward.getRewardId()) ? "있음" : "없음",
                        reward.getDescription());
            }
            table.print();
        }

        System.out.println();
        System.out.println("---------------- [리뷰 목록 (최신순)] ----------------");
        List<ReviewDTO> reviews = detail.getReviews() != null ? detail.getReviews() : Collections.emptyList();
        if (reviews.isEmpty()) {
            System.out.println(" 아직 작성된 리뷰가 없습니다.");
        } else {
            for (ReviewDTO reviewDTO : reviews) {
                String content = (reviewDTO.getContent() != null && !reviewDTO.getContent().isBlank())
                        ? "\"" + reviewDTO.getContent() + "\""
                        : "(내용 없음)";
                System.out.printf(" · ★%d | %s (%s)%n",
                        reviewDTO.getStar(),
                        content,
                        DateTimeUtil.formatDateTime(reviewDTO.getDate()));
            }
        }
        ConsoleIO.printDoubleLine();
    }

    /**
     * 남은 수량 표시: "3개 남음", "품절", "무제한". 서버에서 남은 수량을 받지 못했으면 제공 수량을 보여준다.
     */
    static String remainingText(RewardDTO reward, RewardStatusDTO status) {
        boolean unlimited = reward.getStock() == null || reward.getStock() == DomainRules.UNLIMITED_STOCK;
        if (unlimited || (status != null && status.isUnlimited())) {
            return "무제한";
        }
        if (status == null || status.getRemainingQuantity() == null) {
            return "제공 " + reward.getStock() + "개";
        }
        long remaining = status.getRemainingQuantity();
        return remaining <= 0 ? "품절" : remaining + "개 남음";
    }

    /**
     * 리워드 대표 이미지를 서버에서 내려받아 클라이언트 실행 위치의 images 폴더에 저장한다.
     * (개발명세서 §9: 이미지 파일 저장은 클라이언트가 FileUtil로 수행)
     */
    private void handleDownloadRewardImage(ProjectDetailDTO detail, List<RewardDTO> rewards) {
        List<Long> imageRewardIds = detail.getRewardIdsWithImage();
        if (rewards.isEmpty() || imageRewardIds == null || imageRewardIds.isEmpty()) {
            ConsoleIO.printlnError("이 프로젝트에는 대표 이미지가 등록된 리워드가 없습니다.");
            return;
        }

        int no = ConsoleIO.readIntInRange(
                String.format("· 이미지를 다운로드할 리워드 번호 입력 (1 ~ %d, 0: 취소) : ", rewards.size()),
                0, rewards.size(),
                String.format("리워드 목록의 번호(1 ~ %d)만 선택할 수 있습니다.", rewards.size()));
        if (no == 0) {
            return;
        }
        RewardDTO reward = rewards.get(no - 1);
        long rewardId = reward.getRewardId();
        if (!imageRewardIds.contains(rewardId)) {
            ConsoleIO.printlnError("선택한 리워드(" + reward.getName() + ")에는 등록된 대표 이미지가 없습니다.");
            return;
        }

        ImageDTO downloaded = fetchRewardImage(rewardId);
        if (downloaded == null) {
            return;
        }

        //파일명 앞에 리워드 번호 붙여서 이름 안 겹치게
        downloaded.setName("reward" + rewardId + "_" + FileUtil.extractFileName(downloaded.getName()));

        try {
            Path savedPath = FileUtil.saveImageToDirectory(downloaded, DOWNLOAD_DIR);
            long fileSize = Files.size(savedPath);

            ConsoleIO.printResult("=> [다운로드 완료] 이미지가 저장되었습니다!");
            ConsoleIO.printResult("   - 위치      : " + savedPath.toAbsolutePath().normalize());
            ConsoleIO.printResult(String.format("   - 파일 크기 : %,d bytes", fileSize));
        } catch (Exception e) {
            ReplyPrinter.printError("이미지 저장", e);
        }
    }

    // =========================================================================
    // 네트워크 요청 헬퍼 (패킷 0x09 -> 0x05, 리워드 남은 수량, 이미지 다운로드)
    // =========================================================================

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

    // 리워드별 남은 수량 (rewardId → 상태). 받지 못하면 빈 맵 (화면은 제공 수량으로 대신 표시)
    private Map<Long, RewardStatusDTO> fetchRewardStatuses(long projectId) {
        Map<Long, RewardStatusDTO> result = new HashMap<>();
        RequestRewardListPacket request = new RequestRewardListPacket();
        request.setProjectId(projectId);
        try {
            if (connector.request(request) instanceof ResponseRewardListPacket response && response.getRewards() != null) {
                for (RewardStatusDTO status : response.getRewards()) {
                    result.put(status.getRewardId(), status);
                }
            }
        } catch (Exception ignored) {
            // 남은 수량은 보조 정보라 실패해도 상세 화면은 그대로 보여준다
        }
        return result;
    }

    //리워드 이미지 다운로드: 요청 1번 → 조각 응답 여러 개 (실패면 RESULT FAILED 하나)
    // 메이커 재신청 화면에서 기존 이미지를 유지할 때도 쓴다
    ImageDTO fetchRewardImage(long rewardId) {
        RequestRewardImagePacket request = new RequestRewardImagePacket();
        request.setRewardId(rewardId);
        try {
            SequentialPacketResolver resolver = ImageTransfer.newResolver();
            Packet reply = connector.request(request);                // 첫 응답
            while (reply instanceof ResponseImageChunkPacket chunk) {
                resolver.receive(chunk);
                if (resolver.isFullyReceived()) {
                    return ImageTransfer.unpack(resolver.merge());
                }
                reply = connector.receive();                          // 다음 조각
            }
            ReplyPrinter.printFailure(reply);
        } catch (TimeoutException e) {
            ReplyPrinter.printTimeout();
        } catch (Exception e) {
            ReplyPrinter.printError("리워드 이미지 다운로드", e);
        }
        return null;
    }
}
