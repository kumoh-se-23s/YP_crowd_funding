package ypfunding.client;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.network.ClientTCPConnector;
import ypfunding.client.session.ClientSession;
import ypfunding.client.util.ConsoleIO;
import ypfunding.client.view.AdminCliView;
import ypfunding.client.view.AuthCliView;
import ypfunding.client.view.MakerCliView;
import ypfunding.client.view.ProjectDetailCliView;
import ypfunding.common.type.UserType;

/**
 * ClientTCPConnector로 서버에 연결하고 로그인 상태 및 사용자 역할(MAKER, ADMIN, SUPPORTER)에 따라 화면을 분기
 */
public class ClientMain {

    public static void main(String[] args) {
        try (ClientNetworkConnector connector = new ClientTCPConnector()) {
            System.out.println("서버에 접속 중...");
            connector.start();
            System.out.println("서버 접속 완료");

            AuthCliView authView = new AuthCliView(connector);
            ProjectDetailCliView detailView = new ProjectDetailCliView(connector);
            MakerCliView makerView = new MakerCliView(connector, authView, detailView);
            AdminCliView adminView = new AdminCliView(connector, authView, detailView);
            // TODO [D]
            // SupporterCliView supporterView = new SupporterCliView(connector, authView, detailView);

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
                        // TODO [D]
                        // supporterView.showMainMenu();
                        ConsoleIO.printlnError("서포터 완료되면 이거랑 아래 로그아웃 지우고 위 주석 푸시면 됩니다");
                        authView.logout();
                    }
                }
            }
            System.out.println("프로그램을 종료합니다. 이용해 주셔서 감사합니다.");
        } catch (Exception e) {
            ConsoleIO.printlnError("서버 연결 또는 실행 중 오류가 발생했습니다: " + e.getMessage());
        }
    }
}