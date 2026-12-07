package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.util.ConsoleIO;
import ypfunding.client.util.ReplyPrinter;
import ypfunding.common.constant.DomainRules;
import ypfunding.common.dto.RewardDTO;
import ypfunding.common.dto.RewardStatusDTO;
import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.request.RequestFundPacket;
import ypfunding.common.protocol.packets.request.RequestLikeTogglePacket;
import ypfunding.common.protocol.packets.response.ResponseLikeTogglePacket;
import ypfunding.common.protocol.packets.result.ResultSuccessPacket;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * 프로젝트 상세 화면(ProjectDetailCliView, B)의 상세 작업 메뉴에서 호출되는 서포터 전용 작업.
 * - [평가표 14-신청] 리워드 후원 신청
 * - [평가표 16] 좋아요 등록 / 취소 토글
 * 메뉴 출력과 상세 정보 출력은 ProjectDetailCliView가, 입력과 결과 처리는 이 클래스가 맡는다.
 */
public class SupporterActionView {

    private final ClientNetworkConnector connector;

    public SupporterActionView(ClientNetworkConnector connector) {
        this.connector = connector;
    }

    /**
     * 상세 화면 리워드 목록의 번호로 리워드를 골라 후원을 신청한다. 끝나면 상세 화면으로 돌아간다.
     *
     * @param rewards  상세 화면에 출력한 리워드 목록 (화면 번호 순서)
     * @param statuses 리워드별 남은 수량 (rewardId → 상태)
     */
    public void applyFund(List<RewardDTO> rewards, Map<Long, RewardStatusDTO> statuses) {
        if (rewards.isEmpty()) {
            ConsoleIO.printlnError("이 프로젝트에는 신청할 수 있는 리워드가 없습니다.");
            return;
        }

        System.out.println();
        System.out.println("---------------- [리워드 후원 신청] ----------------");
        int no = ConsoleIO.readIntInRange(
                String.format("· 신청할 리워드 번호 선택 (1 ~ %d, 0: 취소) : ", rewards.size()),
                0, rewards.size(),
                String.format("리워드 목록의 번호(1 ~ %d)만 선택할 수 있습니다.", rewards.size()));
        if (no == 0) {
            ConsoleIO.printlnCancel("후원 신청을 취소했습니다.");
            return;
        }
        RewardDTO reward = rewards.get(no - 1);
        String remaining = ProjectDetailCliView.remainingText(reward, statuses.get(reward.getRewardId()));
        if (remaining.equals("품절")) {
            ConsoleIO.printlnError("품절된 리워드입니다. (" + reward.getName() + ")");
            return;
        }

        System.out.printf("  -> [선택한 리워드] %s | %s | %s%n",
                reward.getName(), ConsoleIO.formatWon(reward.getPrice()), remaining);

        int quantity = ConsoleIO.readIntInRange(
                String.format("· 구매할 리워드 수량 입력 (%d ~ %d개) : ",
                        DomainRules.MIN_FUND_QUANTITY, DomainRules.MAX_FUND_QUANTITY),
                DomainRules.MIN_FUND_QUANTITY, DomainRules.MAX_FUND_QUANTITY);

        long price = reward.getPrice() != null ? reward.getPrice() : 0L;
        System.out.printf("· 총 후원 금액 확인 : %s (%s × %d개)%n",
                ConsoleIO.formatWon(price * quantity), ConsoleIO.formatWon(price), quantity);

        if (!ConsoleIO.readYesNo("· 후원을 확정하시겠습니까? (y/n) : ")) {
            ConsoleIO.printlnCancel("후원 신청을 취소했습니다.");
            return;
        }

        RequestFundPacket request = new RequestFundPacket();
        request.setRewardId(reward.getRewardId());
        request.setQuantity(quantity);

        Packet reply = send(request);
        if (reply instanceof ResultSuccessPacket) {
            ConsoleIO.printlnSuccess("리워드 후원 신청이 완료되었습니다!");
            return;
        }
        ReplyPrinter.printFailure(reply);
    }

    /**
     * 프로젝트 좋아요를 토글한다. 확인 질문 없이 바로 보내고, 결과(눌림/취소)는 서버가 돌려준 값으로 출력한다.
     * (평가표 16: 좋아요와 좋아요 취소를 따로 고르게 하지 않음)
     *
     * @param projectId 좋아요를 누를 프로젝트 번호
     */
    public void toggleLike(long projectId) {
        RequestLikeTogglePacket request = new RequestLikeTogglePacket();
        request.setProjectId(projectId);

        Packet reply = send(request);
        if (reply instanceof ResponseLikeTogglePacket response) {
            ConsoleIO.printlnSuccess(response.isLiked() ? "좋아요를 눌렀습니다." : "좋아요를 취소했습니다.");
            return;
        }
        ReplyPrinter.printFailure(reply);
    }

    // 요청을 보내고 답을 기다린다. 시간 초과면 null
    private Packet send(Packet request) {
        try {
            return connector.request(request);
        } catch (TimeoutException e) {
            return null;
        }
    }
}
