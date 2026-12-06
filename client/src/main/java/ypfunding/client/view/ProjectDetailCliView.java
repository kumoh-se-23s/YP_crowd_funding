package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.session.ClientSession;
import ypfunding.client.util.ConsoleIO;
import ypfunding.common.dto.ImageDTO;
import ypfunding.common.dto.ProjectDTO;
import ypfunding.common.dto.ProjectDetailDTO;
import ypfunding.common.dto.ReviewDTO;
import ypfunding.common.dto.RewardDTO;
import ypfunding.common.protocol.ImageTransfer;
import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.SequentialPacketResolver;
import ypfunding.common.protocol.packets.request.RequestProjectDetailPacket;
import ypfunding.common.protocol.packets.request.RequestRewardImagePacket;
import ypfunding.common.protocol.packets.response.ResponseImageChunkPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectDetailPacket;
import ypfunding.common.protocol.packets.result.ResultFailedPacket;
import ypfunding.common.type.Category;
import ypfunding.common.type.UserType;
import ypfunding.common.util.DateTimeUtil;
import ypfunding.common.util.FileUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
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

    private final ClientNetworkConnector connector;
    // TODO [D]: private final SupporterActionView supporterActionView;

    public ProjectDetailCliView(ClientNetworkConnector connector) {
        this.connector = connector;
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
            ConsoleIO.printlnError("로그인이 필요한 기능입니다.");
            return;
        }

        boolean isSupporter = (ClientSession.getUserType() == UserType.SUPPORTER);

        while (true) {
            ProjectDetailDTO detail = fetchProjectDetail(projectId);
            if (detail == null || detail.getProject() == null) {
                return;
            }

            printProjectDetailContent(detail);

            System.out.println(" [상세 작업 메뉴]");
            System.out.println(" 1. 리워드 대표 이미지 다운로드 (로컬 디렉토리 저장)");
            if (isSupporter) {
                System.out.println(" 2. 리워드 후원 신청 (서포터 전용 — 리워드/수량 선택)");
                System.out.println(" 3. 좋아요 등록 / 취소 토글 (서포터 전용)");
            }
            System.out.println(" 0. 이전 화면으로 돌아가기");
            ConsoleIO.printSingleLine();

            int maxChoice = isSupporter ? 3 : 1;
            int choice = ConsoleIO.readIntInRange("선택 > ", 0, maxChoice);
            switch (choice) {
                case 1 -> handleDownloadRewardImage(detail);
                case 2 -> {
                    // TODO [D ]: 후원 신청 성공 시 프로젝트 목록으로 돌아감
                    // if (supporterActionView.applyFund(detail)) {
                    //     return;
                    // }
                    ConsoleIO.printlnError("리워드 후원 신청(D 담당 SupporterActionView) 연동 대기 중입니다.");
                }
                case 3 -> {
                    // TODO [D]: supporterActionView.toggleLike(projectId);
                    ConsoleIO.printlnError("좋아요 토글(D 담당 SupporterActionView) 연동 대기 중입니다.");
                }
                case 0 -> {
                    return;
                }
            }
        }
    }

    private void printProjectDetailContent(ProjectDetailDTO detail) {
        ProjectDTO projectDTO = detail.getProject();
        Category category = detail.getCategoryName();
        String categoryText = (category != null)
                ? category.getDisplayName() + " (" + category.name() + ")"
                : "미지정";

        String periodText = (projectDTO.getStartDate() != null && projectDTO.getEndDate() != null)
                ? String.format("%s ~ %s (%d일)",
                DateTimeUtil.formatDate(projectDTO.getStartDate()),
                DateTimeUtil.formatDate(projectDTO.getEndDate()),
                projectDTO.getDuration())
                : String.format("승인 대기 중 (펀딩 기간: %d일)", projectDTO.getDuration());

        String deliveryDateText = (detail.getRewardDeliveryDate() != null)
                ? DateTimeUtil.formatDate(detail.getRewardDeliveryDate()) + " (펀딩 종료일)"
                : "펀딩 종료일 (승인 후 확정)";

        System.out.println();
        ConsoleIO.printDoubleLine();
        System.out.printf(" [프로젝트 상세 보기] (#%d)%n", projectDTO.getProjectId());
        ConsoleIO.printDoubleLine();
        System.out.println("• 프로젝트명       : " + projectDTO.getTitle());
        System.out.println("• 카테고리         : " + categoryText);
        System.out.println("• 설명             : " + projectDTO.getDescription());
        System.out.println("• 목표 금액        : " + ConsoleIO.formatWon(projectDTO.getGoal()));
        System.out.println("• 펀딩 기간        : " + periodText);
        System.out.println("• 리워드 제공 시기 : " + deliveryDateText);
        System.out.println("• 승인 상태        : " + projectDTO.getApprovalStatus().name());

        System.out.println();
        System.out.println("---------------- [리워드 목록] ----------------");
        List<RewardDTO> rewards = detail.getRewards() != null ? detail.getRewards() : Collections.emptyList();
        List<Long> imageRewardIds = detail.getRewardIdsWithImage() != null
                ? detail.getRewardIdsWithImage()
                : Collections.emptyList();

        if (rewards.isEmpty()) {
            System.out.println(" 등록된 리워드가 없습니다.");
        } else {
            for (RewardDTO rewardDTO : rewards) {
                boolean hasImage = imageRewardIds.contains(rewardDTO.getRewardId());
                String stockText = (rewardDTO.getStock() == null || rewardDTO.getStock() == 0L)
                        ? "무제한"
                        : rewardDTO.getStock() + "개";
                System.out.printf(" [리워드 #%d] %s%n", rewardDTO.getRewardId(), rewardDTO.getName());
                System.out.printf("   - 가격: %s | 제공 수량: %s | 대표이미지: %s%n",
                        ConsoleIO.formatWon(rewardDTO.getPrice()),
                        stockText,
                        hasImage ? "[있음]" : "[없음]");
                System.out.printf("   - 제공내용: %s%n", rewardDTO.getDescription());
            }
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
                System.out.printf(" • ★%d | %s (%s)%n",
                        reviewDTO.getStar(),
                        content,
                        DateTimeUtil.formatDateTime(reviewDTO.getDate()));
            }
        }
        ConsoleIO.printDoubleLine();
    }

    /**
     * 리워드 대표 이미지를 서버에서 내려받아 원본과 다른 로컬 디렉토리에 저장한다.
     * (개발명세서 §9: 이미지 파일 저장은 클라이언트가 FileUtil로 수행)
     */
    private void handleDownloadRewardImage(ProjectDetailDTO detail) {
        List<Long> imageRewardIds = detail.getRewardIdsWithImage();
        if (imageRewardIds == null || imageRewardIds.isEmpty()) {
            ConsoleIO.printlnError("이 프로젝트에는 대표 이미지가 등록된 리워드가 없습니다.");
            return;
        }

        long rewardId = ConsoleIO.readLong("• 이미지를 다운로드할 리워드 번호 입력 (0: 취소) : ");
        if (rewardId == 0L) {
            return;
        }
        if (!imageRewardIds.contains(rewardId)) {
            ConsoleIO.printlnError("해당 리워드(#" + rewardId + ")에는 등록된 대표 이미지가 없습니다.");
            return;
        }

        Path sourceDir = ConsoleIO.readPath("• 원본 이미지 디렉토리 경로 확인 (비교용, 모르면 엔터) : ", true);
        if (sourceDir == null) {
            sourceDir = (lastUploadedSourceDir != null)
                    ? lastUploadedSourceDir
                    : Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        }

        Path targetDir = ConsoleIO.readPath("• 다운로드 저장할 로컬 디렉토리 경로 입력 (원본과 다른 디렉토리) : ", false);

        if (Files.exists(targetDir) && !Files.isDirectory(targetDir)) {
            ConsoleIO.printlnError("파일 경로가 아니라 저장할 디렉토리(폴더) 경로를 입력해 주세요.");
            return;
        }

        if (!FileUtil.isDifferentDirectory(sourceDir, targetDir)) {
            ConsoleIO.printlnError("원본 이미지와 다른 로컬 디렉토리 경로를 입력해 주세요.");
            return;
        }

        ImageDTO downloaded = fetchRewardImage(rewardId);
        if (downloaded == null) {
            return;
        }

        try {
            Path savedPath = FileUtil.saveImageToDirectory(downloaded, targetDir);
            long fileSize = Files.size(savedPath);

            System.out.println("=> [다운로드 완료] 원본과 다른 로컬 디렉토리에 이미지가 저장되었습니다!");
            System.out.println("   - 저장된 파일 절대 경로 : " + savedPath.toAbsolutePath().normalize());
            System.out.printf("   - 파일 크기             : %,d bytes%n", fileSize);
        } catch (Exception e) {
            ConsoleIO.printlnError("이미지 로컬 저장 중 오류가 발생했습니다: " + e.getMessage());
        }
    }

    // =========================================================================
    // 네트워크 요청 헬퍼 (패킷 0x09 -> 0x05, 이미지 다운로드)
    // =========================================================================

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

    // 리워드 이미지 다운로드: 요청 1번 → 조각 응답 여러 개 (실패면 RESULT FAILED 하나)
    private ImageDTO fetchRewardImage(long rewardId) {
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
            printFailure(reply);
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다.");
        } catch (Exception e) {
            ConsoleIO.printlnError("리워드 이미지 다운로드 중 오류가 발생했습니다: " + e.getMessage());
        }
        return null;
    }

    private void printFailure(Packet reply) {
        if (reply instanceof ResultFailedPacket failed) {
            ConsoleIO.printlnError(failed.getReason());
        } else {
            ConsoleIO.printlnError("예상하지 못한 서버 응답입니다: " + reply.getClass().getSimpleName());
        }
    }
}