package ypfunding.client.util;

import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.result.ResultFailedPacket;

//서버 응답 실패·통신 오류 메세지
public final class ReplyPrinter {

    public static final String TIMEOUT_MESSAGE = "서버 응답 시간이 초과되었습니다. 잠시 후 다시 시도해 주세요.";

    private ReplyPrinter() {
    }


    //실패 응답 출력
    public static void printFailure(Packet reply) {
        if (reply == null) {
            ConsoleIO.printlnError(TIMEOUT_MESSAGE);
        } else if (reply instanceof ResultFailedPacket failed) {
            ConsoleIO.printlnError(failed.getReason());
        } else {
            ConsoleIO.printlnError("예상하지 못한 서버 응답입니다. (응답 종류: " + reply.getClass().getSimpleName() + ")");
        }
    }

    public static void printTimeout() {
        ConsoleIO.printlnError(TIMEOUT_MESSAGE);
    }


    //통신 중 예외메세지 출력
    public static void printError(String action, Exception e) {
        String cause = e.getMessage() == null || e.getMessage().isBlank()
                ? e.getClass().getSimpleName()
                : e.getMessage();
        ConsoleIO.printlnError(action + " 중 오류가 발생했습니다. (원인: " + cause + ")");
    }
}
