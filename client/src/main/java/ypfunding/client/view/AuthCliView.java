package ypfunding.client.view;

import ypfunding.client.network.ClientNetworkConnector;
import ypfunding.client.session.ClientSession;
import ypfunding.client.util.ConsoleIO;
import ypfunding.common.dto.UserDTO;
import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.request.RequestLoginPacket;
import ypfunding.common.protocol.packets.request.RequestLogoutPacket;
import ypfunding.common.protocol.packets.request.RequestPasswordChangePacket;
import ypfunding.common.protocol.packets.request.RequestProfileUpdatePacket;
import ypfunding.common.protocol.packets.request.RequestSignupPacket;
import ypfunding.common.protocol.packets.response.ResponseLoginPacket;
import ypfunding.common.protocol.packets.result.ResultFailedPacket;
import ypfunding.common.protocol.packets.result.ResultSuccessPacket;

import java.util.concurrent.TimeoutException;

/**
 * 비로그인 메뉴 및 마이페이지 개인정보·비밀번호 수정 담당
 * - LOGIN(0x00), LOGOUT(0x02)
 * - SIGNUP(0x01), PROFILE_UPDATE(0x04), PASSWORD_CHANGE(0x05)
 */
public class AuthCliView {

    private final ClientNetworkConnector connector;

    public AuthCliView(ClientNetworkConnector connector) {
        this.connector = connector;
    }

    /**
     * 비로그인 시작 메뉴를 출력하고 프로그램 계속 실행 여부를 반환
     *
     * @return 계속 실행이면 true, 종료(0)이면 false
     */
    public boolean showAnonymousMenu() {
        System.out.println();
        ConsoleIO.printDoubleLine();
        System.out.println("         [ YP 크라우드펀딩 시스템 ]");
        ConsoleIO.printDoubleLine();
        System.out.println(" 1. 로그인");
        System.out.println(" 2. 회원가입 (서포터 전용)");
        System.out.println(" 3. [시연용] 제공 수량 동시성 제어 테스트 (평가표 19)");
        System.out.println(" 0. 프로그램 종료");
        ConsoleIO.printSingleLine();

        int choice = ConsoleIO.readIntInRange("선택 > ", 0, 3);
        switch (choice) {
            case 1 -> handleLogin();
            case 2 -> handleSignup();
            case 3 -> handleConcurrencyDemo();
            case 0 -> {
                return false;
            }
        }
        return true;
    }

    /**
     * 로그인 [REQUEST 0x00 -> RESPONSE 0x00 / RESULT FAILED]
     */
    private void handleLogin() {
        System.out.println();
        String loginId = ConsoleIO.readLine("• 아이디 : ");
        String password = ConsoleIO.readLine("• 비밀번호 : ");

        RequestLoginPacket request = new RequestLoginPacket();
        request.setId(loginId);
        request.setPassword(password);

        try {
            Packet reply = connector.request(request);
            if (reply instanceof ResponseLoginPacket response) {
                UserDTO userDto = response.getUser();
                ClientSession.login(userDto);
                System.out.printf("=> [로그인 성공] %s님(%s), 환영합니다!%n",
                        userDto.getName(), userDto.getUserType().name());
            } else {
                printFailure(reply);
            }
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다.");
        } catch (Exception e) {
            ConsoleIO.printlnError("로그인 통신 중 오류가 발생했습니다: " + e.getMessage());
        }
    }

    /**
     * 로그아웃 [REQUEST 0x02 -> RESULT SUCCESS / FAILED]
     */
    public void logout() {
        try {
            Packet reply = connector.request(new RequestLogoutPacket());
            if (reply instanceof ResultSuccessPacket) {
                ClientSession.logout();
                ConsoleIO.printlnSuccess("로그아웃되었습니다.");
            } else {
                printFailure(reply);
                ClientSession.logout();
            }
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다. 로컬 세션을 종료합니다.");
            ClientSession.logout();
        } catch (Exception e) {
            ConsoleIO.printlnError("로그아웃 통신 중 오류가 발생했습니다: " + e.getMessage());
            ClientSession.logout();
        }
    }

    /**
     * 서포터 회원가입 [REQUEST 0x01 -> RESULT SUCCESS / FAILED]
     */
    private void handleSignup() {
        System.out.println();
        System.out.println("---------------- [서포터 회원가입] ----------------");
        String loginId = ConsoleIO.readNonBlankString("• 아이디 (최대 30자) : ");
        String password = ConsoleIO.readNonBlankString("• 비밀번호 : ");
        String name = ConsoleIO.readNonBlankString("• 이름 (최대 30자) : ");
        String address = ConsoleIO.readNonBlankString("• 주소(배송지) : ");

        RequestSignupPacket request = new RequestSignupPacket();
         request.setLoginId(loginId);
         request.setPassword(password);
         request.setName(name);
         request.setAddress(address);
         sendSimpleResultRequest(request, "회원가입이 완료되었습니다!");
        ConsoleIO.printlnError("회원가입 패킷(0x01) 핸들러 연동 대기 중입니다. (입력 아이디: " + loginId + ")");
    }

    /**
     * 동시성 시연 메뉴 진입 (D 담당 ConcurrencyCliRunner 연결용)
     */
    private void handleConcurrencyDemo() {
        // TODO [D 연동]: ConcurrencyCliRunner.run();
        ConsoleIO.printlnError("동시성 제어 시연 처리.");
    }

    /**
     * 마이페이지 개인정보 및 비밀번호 수정 메뉴
     */
    public void showProfileUpdateMenu() {
        while (true) {
            System.out.println();
            System.out.println("---------------- [개인정보 수정] ----------------");
            UserDTO current = ClientSession.getUserDto();
            if (current != null) {
                System.out.printf(" [현재 정보] 이름: %s | 주소: %s%n",
                        current.getName(), current.getAddress());
                ConsoleIO.printSingleLine();
            }
            System.out.println(" 1. 이름 및 주소(배송지) 변경");
            System.out.println(" 2. 비밀번호 변경 (현재 비밀번호 확인 필수)");
            System.out.println(" 0. 뒤로가기");

            int choice = ConsoleIO.readIntInRange("선택 > ", 0, 2);
            switch (choice) {
                case 1 -> updateNameAndAddress();
                case 2 -> updatePassword();
                case 0 -> {
                    return;
                }
            }
        }
    }

    /**
     * 이름 및 주소(배송지) 변경 [REQUEST 0x04 -> RESULT]
     * 변경 성공 시 ClientSession의 이름·주소도 즉시 갱신
     */
    private void updateNameAndAddress() {
        String newName = ConsoleIO.readNonBlankString("• 새 이름 입력 : ");
        String newAddress = ConsoleIO.readNonBlankString("• 새 주소 입력 : ");

        RequestProfileUpdatePacket request = new RequestProfileUpdatePacket();

        request.setName(newName);
        request.setAddress(newAddress);

        if (sendSimpleResultRequest(request, "개인정보가 수정되었습니다.")) {
            UserDTO current = ClientSession.getUserDto();
                if (current != null) {
                    current.setName(newName);
                    current.setAddress(newAddress);
                    ClientSession.updateUserDto(current);
                }
            }
        ConsoleIO.printlnError("개인정보 수정 패킷(0x04) 핸들러 연동 대기 중입니다. (입력 이름: " + newName + ")");
    }

    /**
     * 비밀번호 변경 [REQUEST 0x05 -> RESULT]
     */
    private void updatePassword() {
        String currentPassword = ConsoleIO.readNonBlankString("• 현재 비밀번호 입력 : ");
        String newPassword = ConsoleIO.readNonBlankString("• 새 비밀번호 입력 : ");

        RequestPasswordChangePacket request = new RequestPasswordChangePacket();

        request.setCurrentPassword(currentPassword);
        request.setNewPassword(newPassword);
        sendSimpleResultRequest(request, "비밀번호가 변경되었습니다.");

        ConsoleIO.printlnError("비밀번호 변경 패킷(0x05) 핸들러 연동 대기 중입니다.");
    }

    /**
     * RESULT(SUCCESS / FAILED)를 반환하는 요청을 공통 처리
     */
    private boolean sendSimpleResultRequest(Packet request, String successMessage) {
        try {
            Packet reply = connector.request(request);
            if (reply instanceof ResultSuccessPacket) {
                ConsoleIO.printlnSuccess(successMessage);
                return true;
            }
            printFailure(reply);
            return false;
        } catch (TimeoutException e) {
            ConsoleIO.printlnError("서버 응답 시간이 초과되었습니다.");
            return false;
        } catch (Exception e) {
            ConsoleIO.printlnError("서버 통신 중 오류가 발생했습니다: " + e.getMessage());
            return false;
        }
    }

    private void printFailure(Packet reply) {
        if (reply instanceof ResultFailedPacket failed) {
            ConsoleIO.printlnError(failed.getReason());
        } else {
            ConsoleIO.printlnError("예상하지 못한 서버 응답입니다: " + reply.getClass().getSimpleName());
        }
    }
}