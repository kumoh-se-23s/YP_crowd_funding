package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.util.ConsoleIO;
import ypfunding.common.constant.DomainRules;
import ypfunding.common.dto.ProjectDetailDTO;
import ypfunding.common.dto.RewardDTO;
import ypfunding.common.dto.RewardStatusDTO;
import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.request.RequestFundPacket;
import ypfunding.common.protocol.packets.request.RequestLikeTogglePacket;
import ypfunding.common.protocol.packets.request.RequestRewardListPacket;
import ypfunding.common.protocol.packets.response.ResponseLikeTogglePacket;
import ypfunding.common.protocol.packets.response.ResponseRewardListPacket;
import ypfunding.common.protocol.packets.result.ResultFailedPacket;
import ypfunding.common.protocol.packets.result.ResultSuccessPacket;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeoutException;

/**
 * 프로젝트 상세 화면(ProjectDetailCliView, B)의 상세 작업 메뉴에서 호출되는 서포터 전용 작업.
 * - [평가표 14-신청] 리워드 후원 신청
 * - [평가표 16] 좋아요 등록 / 취소 토글
 * 메뉴 출력과 상세 정보 출력은 ProjectDetailCliView가, 입력과 결과 처리는 이 클래스가 맡는다.
 */
public class SupporterActionView {

    private static final String TIMEOUT_MESSAGE = "서버 응답 시간이 초과되었습니다. 잠시 후 다시 시도해 주세요.";

    private final ClientNetworkConnector connector;

    public SupporterActionView(ClientNetworkConnector connector) {
        this.connector = connector;
    }

    /**
     * 지금 보고 있는 프로젝트의 리워드 중 하나를 골라 후원을 신청한다.
     *
     * @param detail 상세 화면에 출력 중인 프로젝트 정보 (리워드 목록 포함)
     * @return 후원이 성공하면 true (상세 화면은 프로젝트 목록으로 돌아간다), 실패하거나 취소하면 false
     */
    public boolean applyFund(ProjectDetailDTO detail) {
        List<RewardDTO> rewards = detail.getRewards() != null ? detail.getRewards() : Collections.emptyList();
        if (rewards.isEmpty()) {
            ConsoleIO.printlnError("이 프로젝트에는 신청할 수 있는 리워드가 없습니다.");
            return false;
        }

        System.out.println();
        System.out.println("---------------- [리워드 후원 신청] ----------------");
        RewardDTO reward = selectReward(rewards);
        if (reward == null) {
            System.out.println("=> [취소] 후원 신청을 취소했습니다.");
            return false;
        }

        System.out.printf("  -> [선택한 리워드] %s | %s | 남은 수량: %s%n",
                reward.getName(),
                ConsoleIO.formatWon(reward.getPrice()),
                remainingText(reward, detail.getProject().getProjectId()));

        int quantity = ConsoleIO.readIntInRange(
                String.format("• 구매할 리워드 수량 입력 (%d ~ %d개) : ",
                        DomainRules.MIN_FUND_QUANTITY, DomainRules.MAX_FUND_QUANTITY),
                DomainRules.MIN_FUND_QUANTITY, DomainRules.MAX_FUND_QUANTITY);

        long price = reward.getPrice() != null ? reward.getPrice() : 0L;
        System.out.printf("• 총 후원 금액 확인 : %s (%s × %d개)%n",
                ConsoleIO.formatWon(price * quantity), ConsoleIO.formatWon(price), quantity);

        if (!ConsoleIO.readYesNo("• 후원을 확정하시겠습니까? (y/n) : ")) {
            System.out.println("=> [취소] 후원 신청을 취소했습니다.");
            return false;
        }

        RequestFundPacket request = new RequestFundPacket();
        request.setRewardId(reward.getRewardId());
        request.setQuantity(quantity);

        Packet reply = send(request);
        if (reply instanceof ResultSuccessPacket) {
            ConsoleIO.printlnSuccess("리워드 후원 신청이 완료되었습니다! 프로젝트 목록으로 돌아갑니다.");
            return true;
        }
        printFailure(reply);
        return false;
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
            if (response.isLiked()) {
                ConsoleIO.printlnSuccess("좋아요를 눌렀습니다. ♥");
            } else {
                ConsoleIO.printlnSuccess("좋아요를 취소했습니다.");
            }
            return;
        }
        printFailure(reply);
    }

    // 리워드를 1번부터 다시 보여주고 목록 번호로 고르게 한다. 실제 reward_id는 화면 안에서만 연결한다. 0이면 취소(null)
    private RewardDTO selectReward(List<RewardDTO> rewards) {
        for (int i = 0; i < rewards.size(); i++) {
            RewardDTO reward = rewards.get(i);
            boolean unlimited = reward.getStock() == null || reward.getStock() == DomainRules.UNLIMITED_STOCK;
            System.out.printf("   %d. %s | %s | 제공 수량: %s%n", i + 1, reward.getName(),
                    ConsoleIO.formatWon(reward.getPrice()), unlimited ? "무제한" : reward.getStock() + "개");
        }
        int no = ConsoleIO.readIntInRange(
                String.format("• 신청할 리워드 선택 (1 ~ %d, 0: 취소) : ", rewards.size()), 0, rewards.size());
        return no == 0 ? null : rewards.get(no - 1);
    }

    /**
     * 고른 리워드의 남은 수량(제공 수량 − 후원된 수량)을 서버에 물어 표시용 문자열로 돌려준다.
     * 조회에 실패하면 제공 수량을 대신 보여준다 (최종 판단은 신청 때 서버가 한다).
     */
    private String remainingText(RewardDTO reward, Long projectId) {
        if (reward.getStock() == null || reward.getStock() == DomainRules.UNLIMITED_STOCK) {
            return "무제한";
        }
        if (projectId != null) {
            RequestRewardListPacket request = new RequestRewardListPacket();
            request.setProjectId(projectId);
            if (send(request) instanceof ResponseRewardListPacket response && response.getRewards() != null) {
                for (RewardStatusDTO status : response.getRewards()) {
                    if (reward.getRewardId().equals(status.getRewardId())) {
                        return status.isUnlimited() ? "무제한" : status.getRemainingQuantity() + "개";
                    }
                }
            }
        }
        return "확인 불가 (제공 수량 " + reward.getStock() + "개)";
    }

    // 요청을 보내고 답을 기다린다. 시간 초과면 null
    private Packet send(Packet request) {
        try {
            return connector.request(request);
        } catch (TimeoutException e) {
            return null;
        }
    }

    private static void printFailure(Packet reply) {
        if (reply == null) {
            ConsoleIO.printlnError(TIMEOUT_MESSAGE);
        } else if (reply instanceof ResultFailedPacket failed) {
            ConsoleIO.printlnError(failed.getReason());
        } else {
            ConsoleIO.printlnError("예상하지 못한 응답입니다: " + reply.getClass().getSimpleName());
        }
    }
}
