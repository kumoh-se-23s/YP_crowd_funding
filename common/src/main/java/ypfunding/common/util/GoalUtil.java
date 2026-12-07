package ypfunding.common.util;

import ypfunding.common.constant.DomainRules;
import ypfunding.common.dto.RewardDTO;

import java.util.List;

//목표 금액 규칙: 수량 제한 리워드만 있으면 전부 팔아도 목표에 못 미치는 일이 없게
public final class GoalUtil {
    private GoalUtil() {
    }

    //리워드를 모두 판매했을 때의 금액(가격 × 제공 수량의 합).
    public static Long maxReachableAmount(List<RewardDTO> rewards) {
        if (rewards == null || rewards.isEmpty()) {
            return null;
        }
        long sum = 0L;
        for (RewardDTO reward : rewards) {
            Long stock = reward.getStock();
            if (stock == null || stock == DomainRules.UNLIMITED_STOCK) {
                return null;
            }
            long price = reward.getPrice() == null ? 0L : reward.getPrice();
            try {
                sum = Math.addExact(sum, Math.multiplyExact(price, stock));
            } catch (ArithmeticException e) {
                return null; // long 범위를 넘으면 사실상 상한 없음
            }
        }
        return sum;
    }

    // 목표 금액이 도달 가능한지
    public static boolean isReachable(long goal, List<RewardDTO> rewards) {
        Long max = maxReachableAmount(rewards);
        return max == null || goal <= max;
    }
}
