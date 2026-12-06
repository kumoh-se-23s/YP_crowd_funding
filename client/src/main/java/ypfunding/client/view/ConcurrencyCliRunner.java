package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.network.ClientTCPConnector;
import ypfunding.client.util.ConsoleIO;
import ypfunding.common.dto.ProjectQueryDTO;
import ypfunding.common.dto.RewardStatusDTO;
import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.request.RequestFundPacket;
import ypfunding.common.protocol.packets.request.RequestLoginPacket;
import ypfunding.common.protocol.packets.request.RequestProjectListPacket;
import ypfunding.common.protocol.packets.request.RequestRewardListPacket;
import ypfunding.common.protocol.packets.response.ResponseLoginPacket;
import ypfunding.common.protocol.packets.response.ResponseProjectListPacket;
import ypfunding.common.protocol.packets.response.ResponseRewardListPacket;
import ypfunding.common.protocol.packets.result.ResultFailedPacket;
import ypfunding.common.protocol.packets.result.ResultSuccessPacket;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeoutException;

/**
 * [평가표 19] 제공 수량 동시성 제어 시연 실행기 (D 담당)
 * 여러 서포터가 같은 리워드에 동시에 신청했을 때, 남은 수량만큼만 성공하고 나머지는 품절 처리되는 것을 보여준다.
 *
 * 시연 전제
 * - 한 사람은 한 프로젝트에 한 번만 후원할 수 있으므로, 인원 수만큼 동시 신청 계정(user01 ~ userNN)이 사전 데이터에 있어야 한다.
 * - 시연 계정들은 대상 프로젝트에 후원 기록이 없어야 한다.
 * - 서버가 연결 하나에 로그인 한 명을 묶으므로, 계정마다 따로 접속해 각자 로그인한 뒤 동시에 신청한다.
 * - 한 번 실행하면 남은 수량이 줄어들므로, 다시 시연하려면 사전 데이터를 다시 넣는다.
 */
public class ConcurrencyCliRunner {

    // TODO: 사전 데이터(seed)에 넣은 시연 계정 규칙과 비밀번호로 맞추기
    private static final String DEMO_LOGIN_ID_PREFIX = "user";
    private static final String DEMO_PASSWORD = "userpw";

    private static final int MIN_SUPPORTERS = 2;
    private static final int MAX_SUPPORTERS = 20;
    private static final int DEMO_QUANTITY = 1;     // 요구사항 문구("먼저 처리된 한 명만 리워드를 받는다")에 맞춰 1개 고정

    // 시연 결과 한 줄
    private record Outcome(String loginId, Kind kind, String message) {
    }

    private enum Kind {SUCCESS, SOLD_OUT_OR_REJECTED, ERROR}

    /**
     * 시연 메뉴를 실행한다. 비로그인 메뉴(AuthCliView)의 3번에서 호출한다.
     * 리워드의 남은 수량은 시연 전·후에 조회용 연결(첫 번째 시연 계정으로 로그인)로 확인한다.
     */
    public void run() {
        System.out.println();
        System.out.println("============ [리워드 동시 신청 (제공 수량 동시성 제어)] ============");

        try (ClientNetworkConnector probe = new ClientTCPConnector()) {
            probe.start();
            String loginError = login(probe, demoLoginId(1));
            if (loginError != null) {
                ConsoleIO.printlnError("동시 신청 계정(" + demoLoginId(1) + ") 로그인 실패: " + loginError);
                return;
            }

            // 1. 대상 프로젝트 → 리워드 고르기 + 시연 전 남은 수량
            ProjectQueryDTO project = selectProject(probe);
            if (project == null) {
                System.out.println("=> [취소] 동시 신청을 취소했습니다.");
                return;
            }
            long projectId = project.getProjectId();
            List<RewardStatusDTO> rewards = requestRewards(probe, projectId);
            if (rewards == null) {
                return;
            }
            RewardStatusDTO target = selectReward(rewards);
            if (target == null) {
                System.out.println("=> [취소] 동시 신청을 취소했습니다.");
                return;
            }
            System.out.printf("  -> [선택한 리워드] %s | 제공 수량: %s | 남은 수량: %s%n",
                    target.getName(),
                    target.isUnlimited() ? "무제한" : target.getStock() + "개",
                    remainingText(target));

            if (!confirmTarget(target)) {
                System.out.println("=> [취소] 동시 신청을 취소했습니다.");
                return;
            }

            // 2. 인원과 수량
            int count = ConsoleIO.readIntInRange(
                    String.format("• 동시에 신청할 서포터 수 (%d ~ %d) : ", MIN_SUPPORTERS, MAX_SUPPORTERS),
                    MIN_SUPPORTERS, MAX_SUPPORTERS);
            System.out.println("• 신청 수량 : " + DEMO_QUANTITY + "개 (고정)");
            if (!ConsoleIO.readYesNo("• 동시 신청을 시작하시겠습니까? (y/n) : ")) {
                System.out.println("=> [취소] 동시 신청을 취소했습니다.");
                return;
            }

            // 3. 동시 신청
            Queue<Outcome> outcomes = runAll(target.getRewardId(), count);
            if (outcomes == null) {
                return;
            }
            int success = printOutcomes(outcomes);

            // 4. 시연 후 남은 수량
            printAfter(probe, projectId, target, success);
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다.");
        } catch (Exception e) {
            ConsoleIO.printlnError("동시 신청 중 통신 오류가 발생했습니다: " + e.getMessage());
        }

        ConsoleIO.readLine("엔터를 누르면 시작 화면으로 돌아갑니다.");
    }

    // =========================================================================
    // 대상 리워드
    // =========================================================================

    // 프로젝트의 리워드와 남은 수량을 받아온다. 실패하면 메시지를 출력하고 null
    private List<RewardStatusDTO> requestRewards(ClientNetworkConnector connector, long projectId)
            throws TimeoutException {
        RequestRewardListPacket request = new RequestRewardListPacket();
        request.setProjectId(projectId);
        Packet reply = connector.request(request);
        if (reply instanceof ResponseRewardListPacket response) {
            List<RewardStatusDTO> rewards = response.getRewards();
            if (rewards == null || rewards.isEmpty()) {
                ConsoleIO.printlnError("이 프로젝트에는 리워드가 없습니다.");
                return null;
            }
            return rewards;
        }
        printFailure(reply);
        return null;
    }

    // 프로젝트 목록을 1번부터 보여주고 목록 번호로 고르게 한다. 0이면 취소(null)
    private ProjectQueryDTO selectProject(ClientNetworkConnector connector) throws TimeoutException {
        Packet reply = connector.request(new RequestProjectListPacket());
        if (!(reply instanceof ResponseProjectListPacket response)) {
            printFailure(reply);
            return null;
        }
        List<ProjectQueryDTO> projects = response.getProjects();
        if (projects == null || projects.isEmpty()) {
            ConsoleIO.printlnError("동시 신청할 프로젝트가 없습니다.");
            return null;
        }
        System.out.println(" [프로젝트 목록]");
        for (int i = 0; i < projects.size(); i++) {
            System.out.printf("   %d. %s%n", i + 1, projects.get(i).getTitle());
        }
        int no = ConsoleIO.readIntInRange(
                String.format("• 대상 프로젝트 선택 (1 ~ %d, 0: 취소) : ", projects.size()), 0, projects.size());
        return no == 0 ? null : projects.get(no - 1);
    }

    // 리워드를 1번부터 보여주고 목록 번호로 고르게 한다. 실제 reward_id는 화면 안에서만 쓴다. 0이면 취소(null)
    private RewardStatusDTO selectReward(List<RewardStatusDTO> rewards) {
        System.out.println(" [리워드 목록]");
        for (int i = 0; i < rewards.size(); i++) {
            RewardStatusDTO r = rewards.get(i);
            System.out.printf("   %d. %s | 남은 수량: %s%n", i + 1, r.getName(), remainingText(r));
        }
        int no = ConsoleIO.readIntInRange(
                String.format("• 대상 리워드 선택 (1 ~ %d, 0: 취소) : ", rewards.size()), 0, rewards.size());
        return no == 0 ? null : rewards.get(no - 1);
    }

    // 남은 수량이 1이 아니면 정상 결과를 먼저 안내하고 진행할지 묻는다
    private boolean confirmTarget(RewardStatusDTO target) {
        if (target.isUnlimited()) {
            System.out.println("=> [안내] 무제한 리워드입니다 — 모두 성공하는 것이 정상입니다.");
            return ConsoleIO.readYesNo("• 그대로 진행하시겠습니까? (y/n) : ");
        }
        long remaining = target.getRemainingQuantity() != null ? target.getRemainingQuantity() : 0L;
        if (remaining != 1) {
            System.out.printf("=> [안내] 남은 수량: %d개 — 성공은 최대 %d건이 정상입니다.%n", remaining, remaining);
            return ConsoleIO.readYesNo("• 그대로 진행하시겠습니까? (y/n) : ");
        }
        return true;
    }

    // =========================================================================
    // 동시 신청 (시연용)
    // =========================================================================

    // 시연 계정들을 접속·로그인시킨 뒤 동시에 신청한다. 처리된 순서대로 결과가 쌓인다
    private Queue<Outcome> runAll(long rewardId, int count) {
        Queue<Outcome> outcomes = new ConcurrentLinkedQueue<>();
        CountDownLatch ready = new CountDownLatch(count);          // 모두 로그인을 마칠 때까지
        CountDownLatch go = new CountDownLatch(1);                 // 동시에 출발 신호
        CountDownLatch done = new CountDownLatch(count);           // 모두 끝날 때까지

        List<Thread> threads = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            String loginId = demoLoginId(i);
            Thread t = new Thread(() -> runOne(loginId, rewardId, ready, go, done, outcomes), "demo-" + loginId);
            threads.add(t);
            t.start();
        }

        try {
            ready.await();
            System.out.printf(" [준비] 동시 신청 계정 %d명 로그인 완료 (%s ~ %s)%n", count, demoLoginId(1), demoLoginId(count));
            System.out.printf(" [시작] %d명이 동시에 신청합니다...%n", count);
            ConsoleIO.printSingleLine();
            go.countDown();
            done.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            ConsoleIO.printlnError("동시 신청이 중단되었습니다.");
            return null;
        }
        return outcomes;
    }

    // 계정 하나: 접속 → 로그인 → 출발 신호 대기 → 후원 신청 → 결과 기록
    private void runOne(String loginId, long rewardId,
                        CountDownLatch ready, CountDownLatch go, CountDownLatch done,
                        Queue<Outcome> outcomes) {
        boolean readySignaled = false;
        try (ClientNetworkConnector connector = new ClientTCPConnector()) {
            connector.start();
            String loginError = login(connector, loginId);
            ready.countDown();
            readySignaled = true;
            if (loginError != null) {
                outcomes.add(new Outcome(loginId, Kind.ERROR, "로그인 실패 - " + loginError));
                return;
            }

            go.await();
            RequestFundPacket request = new RequestFundPacket();
            request.setRewardId(rewardId);
            request.setQuantity(DEMO_QUANTITY);

            Packet reply = connector.request(request);
            if (reply instanceof ResultSuccessPacket) {
                outcomes.add(new Outcome(loginId, Kind.SUCCESS, "성공"));
            } else if (reply instanceof ResultFailedPacket failed) {
                outcomes.add(new Outcome(loginId, Kind.SOLD_OUT_OR_REJECTED, "실패 - " + failed.getReason()));
            } else {
                outcomes.add(new Outcome(loginId, Kind.ERROR, "예상하지 못한 응답"));
            }
        } catch (TimeoutException e) {
            outcomes.add(new Outcome(loginId, Kind.ERROR, "서버 응답 시간 초과"));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            outcomes.add(new Outcome(loginId, Kind.ERROR, "중단됨"));
        } catch (Exception e) {
            outcomes.add(new Outcome(loginId, Kind.ERROR, "통신 오류 - " + e.getMessage()));
        } finally {
            if (!readySignaled) {
                ready.countDown();      // 접속에서 실패해도 다른 계정들이 기다리지 않게
            }
            done.countDown();
        }
    }

    // 처리 순서대로 출력하고 성공 건수를 돌려준다
    private int printOutcomes(Queue<Outcome> outcomes) {
        int success = 0;
        int rejected = 0;
        int error = 0;
        for (Outcome o : outcomes) {
            System.out.printf(" %-8s | %s%n", o.loginId(), o.message());
            switch (o.kind()) {
                case SUCCESS -> success++;
                case SOLD_OUT_OR_REJECTED -> rejected++;
                case ERROR -> error++;
            }
        }
        ConsoleIO.printSingleLine();
        System.out.printf("=> [결과] 성공 %d건 / 품절 %d건 / 기타 오류 %d건%n", success, rejected, error);
        return success;
    }

    // 시연 후 남은 수량을 다시 조회해 초과 판매가 없었는지 보여준다
    private void printAfter(ClientNetworkConnector probe, long projectId, RewardStatusDTO before, int success)
            throws TimeoutException {
        List<RewardStatusDTO> rewards = requestRewards(probe, projectId);
        if (rewards == null) {
            return;
        }
        for (RewardStatusDTO after : rewards) {
            if (!before.getRewardId().equals(after.getRewardId())) {
                continue;
            }
            if (after.isUnlimited()) {
                System.out.printf("   [%s] 남은 수량: 무제한%n", after.getName());
                return;
            }
            long beforeRemaining = before.getRemainingQuantity() != null ? before.getRemainingQuantity() : 0L;
            long afterRemaining = after.getRemainingQuantity() != null ? after.getRemainingQuantity() : 0L;
            boolean noOversell = success <= beforeRemaining && afterRemaining == beforeRemaining - success;
            System.out.printf("   [%s] 남은 수량: %d개 %s%n", after.getName(), afterRemaining,
                    noOversell ? "(초과 판매 없음)" : "(확인 필요: 신청 전 " + beforeRemaining + "개, 성공 " + success + "건)");
            return;
        }
    }

    // =========================================================================
    // 공통
    // =========================================================================

    // 로그인 성공이면 null, 실패면 사유
    private String login(ClientNetworkConnector connector, String loginId) throws TimeoutException {
        RequestLoginPacket request = new RequestLoginPacket();
        request.setId(loginId);
        request.setPassword(DEMO_PASSWORD);
        Packet reply = connector.request(request);
        if (reply instanceof ResponseLoginPacket) {
            return null;
        }
        if (reply instanceof ResultFailedPacket failed) {
            return failed.getReason();
        }
        return "예상하지 못한 응답";
    }

    private static String remainingText(RewardStatusDTO r) {
        if (r.isUnlimited()) {
            return "무제한";
        }
        return (r.getRemainingQuantity() != null ? r.getRemainingQuantity() : 0L) + "개";
    }

    private static void printFailure(Packet reply) {
        if (reply instanceof ResultFailedPacket failed) {
            ConsoleIO.printlnError(failed.getReason());
        } else {
            ConsoleIO.printlnError("예상하지 못한 응답입니다: " + (reply == null ? "없음" : reply.getClass().getSimpleName()));
        }
    }

    private static String demoLoginId(int index) {
        return String.format("%s%02d", DEMO_LOGIN_ID_PREFIX, index);
    }
}
