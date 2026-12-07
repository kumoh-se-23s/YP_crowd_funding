package ypfunding.client;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.network.ClientTCPConnector;
import ypfunding.client.session.ClientSession;
import ypfunding.client.util.ConsoleIO;
import ypfunding.client.view.AdminCliView;
import ypfunding.client.view.AuthCliView;
import ypfunding.client.view.MakerCliView;
import ypfunding.client.view.ProjectDetailCliView;
import ypfunding.client.view.SupporterCliView;
import ypfunding.common.protocol.PacketLogger;
import ypfunding.common.type.UserType;

public class ClientMain {

    public static void main(String[] args) {
        PacketLogger.setEnabled(false);
        ConsoleIO.clearScreen();
        try (ClientNetworkConnector connector = new ClientTCPConnector()) {
            System.out.println("서버에 접속 중...");
            connector.start();
            System.out.println("서버 접속 완료");

            AuthCliView authView = new AuthCliView(connector);
            ProjectDetailCliView detailView = new ProjectDetailCliView(connector);
            MakerCliView makerView = new MakerCliView(connector, authView, detailView);
            AdminCliView adminView = new AdminCliView(connector, authView, detailView);
            SupporterCliView supporterView = new SupporterCliView(connector, authView, detailView);

            boolean running = true;
            while (running) {
                if (!ClientSession.isLoggedIn()) {
                    running = authView.showAnonymousMenu();
                } else {
                    UserType role = ClientSession.getUserType();
                    if (role == UserType.MAKER) {
                        makerView.showMainMenu();
                    } else if (role == UserType.ADMIN) {
                        adminView.showMainMenu();
                    } else if (role == UserType.SUPPORTER) {
                        supporterView.showMainMenu();
                    }
                }
            }
            System.out.println("프로그램을 종료합니다. 이용해 주셔서 감사합니다.");
        } catch (Exception e) {
            ConsoleIO.printlnError("서버에 연결하지 못했거나 실행 중 오류가 발생했습니다. (원인: " + rootCause(e) + ")");
        }
    }

    // 가장 안쪽 원인의 종류랑 메시지 포맷팅
    private static String rootCause(Throwable e) {
        Throwable cause = e;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        return cause.getClass().getSimpleName() + (message == null || message.isBlank() ? "" : ": " + message);
    }
}