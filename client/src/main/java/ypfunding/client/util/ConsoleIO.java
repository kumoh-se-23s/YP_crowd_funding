package ypfunding.client.util;

import ypfunding.common.type.Category;

import java.io.Console;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

/**
 * 콘솔 입출력 검증(숫자, 문자열, Y/N, 파일 경로, 카테고리 선택) 및 포맷팅을 담당하는 유틸리티 클래스.
 */
public final class ConsoleIO {

    // 터미널(cmd, PowerShell, Windows Terminal)에서 실행 중인지. IDE 실행 창이나 입력 리다이렉트면 false
    private static final boolean TERMINAL = isTerminal();

    //모든 Scanner 객체는 ConsoleIO 아래에서 관리
    // 터미널이면 콘솔 인코딩(한글 Windows는 CP949)으로 읽어야 한글 입력이 깨지지 않는다
    private static final Scanner SCANNER = new Scanner(System.in, inputCharset());

    // 마지막 입력 이후 출력한 결과 메시지. 화면을 지운 뒤 새 화면 맨 위에 다시 보여준다
    private static final List<String> RESULT_LINES = new ArrayList<>();

    //유틸 클래스 -> 생성자 호출 방지
    private ConsoleIO() {
    }

    private static boolean isTerminal() {
        Console console = System.console();
        return console != null && console.isTerminal();
    }

    private static Charset inputCharset() {
        if (!TERMINAL) {
            return Charset.defaultCharset();
        }
        try {
            return Charset.forName(System.getProperty("stdin.encoding"));
        } catch (RuntimeException e) {
            return Charset.defaultCharset();
        }
    }

    // =========================================================================
    // 화면 전환
    // =========================================================================

    /**
     * 콘솔 화면을 지우고, 직전 화면에서 출력한 결과 메시지를 새 화면 맨 위에 다시 보여준다.
     * 터미널이 아니면(IDE 실행 창 등) 지우지 않고 빈 줄만 출력한다.
     */
    public static void clearScreen() {
        List<String> carried = new ArrayList<>(RESULT_LINES);
        RESULT_LINES.clear();
        if (!TERMINAL) {
            System.out.println();
            return;
        }
        System.out.flush();
        try {
            if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
                new ProcessBuilder("cmd", "/c", "cls").inheritIO().start().waitFor();
            } else {
                System.out.print("\033[H\033[2J\033[3J");
                System.out.flush();
            }
        } catch (IOException e) {
            System.out.println();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (!carried.isEmpty()) {
            carried.forEach(System.out::println);
            System.out.println();
        }
    }

    /**
     * 안내 문구를 보여주고 엔터를 기다린다. 무엇을 입력했든 엔터를 치면 넘어간다.
     */
    public static void waitEnter() {
        readLine("돌아가려면 Enter를 누르세요. ");
    }

    // =========================================================================
    // 입력
    // =========================================================================

    /**
     * 프롬프트를 출력 후 한 라인의 문자열 입력받음
     *
     * @param prompt 안내 문구
     * @return 입력받은 문자열
     */
    public static String readLine(String prompt) {
        System.out.print(prompt);
        if (!SCANNER.hasNextLine()) {
            return "";
        }
        String line = SCANNER.nextLine().trim();
        RESULT_LINES.clear(); // 입력을 받았으면 앞의 결과 메시지는 이미 본 것
        return line;
    }

    /**
     * 빈 문자열을 허용 X 문자열을 입력받음
     *
     * @param prompt 안내 문구
     * @return 비어있지 않은 문자열
     */
    public static String readNonBlankString(String prompt) {
        while (true) {
            String input = readLine(prompt);
            if (!input.isBlank()) {
                return input;
            }
            printlnError("값을 비워둘 수 없습니다. 다시 입력해 주세요.");
        }
    }

    /**
     * int 입력 받는 메소드 int가 아니면 재입력을 요구
     *
     * @param prompt 안내 문구
     * @return 입력받은 정수
     */
    public static int readInt(String prompt) {
        while (true) {
            String input = readLine(prompt);
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                printlnError("유효한 숫자를 입력해 주세요.");
            }
        }
    }

    /**
     * 지정된 범위(min ~ max) 내의 int 입력 받기.
     *
     * @param prompt 안내 문구
     * @param min    최소값 (포함)
     * @param max    최대값 (포함)
     * @return 범위 내의 정수
     */
    public static int readIntInRange(String prompt, int min, int max) {
        return readIntInRange(prompt, min, max, String.format("%d ~ %d 사이의 번호를 입력해 주세요.", min, max));
    }

    /**
     * 지정된 범위(min ~ max) 내의 int 입력 받기. 범위 밖이면 outOfRangeMessage를 출력하고 다시 입력받는다.
     */
    public static int readIntInRange(String prompt, int min, int max, String outOfRangeMessage) {
        while (true) {
            int value = readInt(prompt);
            if (min <= value && value <= max) {
                return value;
            }
            printlnError(outOfRangeMessage);
        }
    }

    /**
     * long 입력 받기
     *
     * @param prompt 안내 문구
     * @return 입력받은 long 값
     */
    public static long readLong(String prompt) {
        while (true) {
            String input = readLine(prompt);
            try {
                return Long.parseLong(input);
            } catch (NumberFormatException e) {
                printlnError("유효한 숫자를 입력해 주세요.");
            }
        }
    }

    /**
     * 지정된 범위(min ~ ) 내의 long 입력 받기
     *
     * @param prompt 안내 문구
     * @param min    최소값 (포함)
     * @return min 이상의 long 값
     */
    public static long readLongMin(String prompt, long min) {
        while (true) {
            long value = readLong(prompt);
            if (value >= min) {
                return value;
            }
            printlnError(min + " 이상의 숫자를 입력해 주세요.");
        }
    }

    /**
     * 지정된 범위(min ~ max) 내의 long 입력 받기
     */
    public static long readLongInRange(String prompt, long min, long max) {
        while (true) {
            long value = readLong(prompt);
            if (min <= value && value <= max) {
                return value;
            }
            printlnError(String.format(Locale.KOREA, "%,d ~ %,d 사이의 숫자를 입력해 주세요.", min, max));
        }
    }

    /**
     * y , n을 입력받아 boolean으로 반환
     *
     * @param prompt 안내 문구
     * @return y/yes이면 true, n/no이면 false
     */
    public static boolean readYesNo(String prompt) {
        while (true) {
            String input = readLine(prompt).toLowerCase(Locale.ROOT);
            if (input.equals("y") || input.equals("yes")) {
                return true;
            }
            if (input.equals("n") || input.equals("no")) {
                return false;
            }
            printlnError("'y' 또는 'n'을 입력해 주세요.");
        }
    }

    /**
     * 로컬 파일/디렉토리 경로를 입력받아 Path 객체로 반환
     *
     * @param prompt     안내 문구
     * @param allowBlank 엔터(빈 값) 허용 여부
     * @return 입력받은 Path (allowBlank가 true이고 빈 값이면 null)
     */
    public static Path readPath(String prompt, boolean allowBlank) {
        while (true) {
            String input = readLine(prompt);
            if (input.isBlank()) {
                if (allowBlank) {
                    return null;
                }
                printlnError("경로를 입력해 주세요.");
                continue;
            }
            // 따옴표로 감싸서 붙여넣은 경우 제거
            String cleaned = input.replace("\"", "").replace("'", "").trim();
            try {
                return Paths.get(cleaned);
            } catch (InvalidPathException e) {
                printlnError("올바르지 않은 경로 형식입니다: " + e.getMessage());
            }
        }
    }


    // =========================================================================
    // 수정 화면용: 위에 (기존 내용: ...) 출력, 그냥 Enter면 기존 값을 그대로 유지
    // =========================================================================

    public static void printCurrent(String text) {
        System.out.println("  (기존 내용: " + text + ")");
    }

    public static String readStringOrKeep(String prompt, String current) {
        printCurrent(current);
        String input = readLine(prompt);
        return input.isBlank() ? current : input;
    }

    public static long readLongOrKeep(String prompt, long min, long current, String currentText) {
        printCurrent(currentText);
        while (true) {
            String input = readLine(prompt);
            if (input.isBlank()) {
                return current;
            }
            try {
                long value = Long.parseLong(input);
                if (value >= min) {
                    return value;
                }
                printlnError(min + " 이상의 숫자를 입력해 주세요.");
            } catch (NumberFormatException e) {
                printlnError("유효한 숫자를 입력해 주세요.");
            }
        }
    }

    public static int readIntOrKeep(String prompt, int min, int max, int current, String currentText) {
        printCurrent(currentText);
        while (true) {
            String input = readLine(prompt);
            if (input.isBlank()) {
                return current;
            }
            try {
                int value = Integer.parseInt(input);
                if (min <= value && value <= max) {
                    return value;
                }
                printlnError(String.format("%d ~ %d 사이의 숫자를 입력해 주세요.", min, max));
            } catch (NumberFormatException e) {
                printlnError("유효한 숫자를 입력해 주세요.");
            }
        }
    }

    public static Category selectCategoryOrKeep(Category current) {
        printCategories();
        int n = Category.values().length;
        int choice = readIntOrKeep("· 카테고리 번호 선택 (1~" + n + " 중 1개, Enter: 유지) : ", 1, n,
                current.ordinal() + 1, current.getDisplayName());
        return Category.values()[choice - 1];
    }

    public static Category selectSingleCategory() {
        printCategories();
        int choice = readIntInRange("· 카테고리 번호 선택 (1~" + Category.values().length + " 중 1개) : ",
                1, Category.values().length);
        return Category.values()[choice - 1];
    }

    // 카테고리 목록을 한 줄에 6개씩, 칸을 맞춰 출력한다
    public static void printCategories() {
        Category[] categories = Category.values();
        int width = 0;
        for (Category c : categories) {
            width = Math.max(width, displayWidth(c.getDisplayName()));
        }
        System.out.println("· 카테고리 목록 :");
        for (int i = 0; i < categories.length; i++) {
            System.out.print(String.format(" [%2d] ", i + 1) + padRight(categories[i].getDisplayName(), width + 1));
            if ((i + 1) % 6 == 0 || i == categories.length - 1) {
                System.out.println();
            }
        }
    }

    // =========================================================================
    // 출력 형식
    // =========================================================================

    /**
     * 원 단위로 포매팅
     *
     * @param amount 금액
     * @return 포맷된 문자열 (예: "500,000원")
     */
    public static String formatWon(Long amount) {
        if (amount == null) {
            return "0원";
        }
        return String.format(Locale.KOREA, "%,d원", amount);
    }

    /**
     * 화면에서 차지하는 칸 수. 한글·한자·전각 문자는 2칸, 나머지는 1칸으로 센다.
     */
    public static int displayWidth(String text) {
        if (text == null) {
            return 0;
        }
        int width = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            width += isWide(cp) ? 2 : 1;
            i += Character.charCount(cp);
        }
        return width;
    }

    private static boolean isWide(int cp) {
        return (cp >= 0x1100 && cp <= 0x115F)      // 한글 자모
                || (cp >= 0x2E80 && cp <= 0xA4CF)  // 한중일 문자, 한글 호환 자모
                || (cp >= 0xAC00 && cp <= 0xD7A3)  // 한글 음절
                || (cp >= 0xF900 && cp <= 0xFAFF)
                || (cp >= 0xFE30 && cp <= 0xFE4F)
                || (cp >= 0xFF00 && cp <= 0xFF60)  // 전각 기호
                || (cp >= 0xFFE0 && cp <= 0xFFE6)
                || (cp >= 0x1F300 && cp <= 0x1FAFF); // 이모지
    }

    /**
     * 화면 칸 수 기준으로 오른쪽을 공백으로 채운다
     */
    public static String padRight(String text, int width) {
        String s = text == null ? "" : text;
        return s + " ".repeat(Math.max(0, width - displayWidth(s)));
    }

    /**
     * 화면 칸 수 기준으로 왼쪽을 공백으로 채운다 (금액·숫자 오른쪽 정렬용)
     */
    public static String padLeft(String text, int width) {
        String s = text == null ? "" : text;
        return " ".repeat(Math.max(0, width - displayWidth(s))) + s;
    }

    /**
     * 구분선(60자 '=')을 출력
     */
    public static void printDoubleLine() {
        System.out.println("============================================================");
    }

    /**
     * 구분선(60자 '-')을 출력
     */
    public static void printSingleLine() {
        System.out.println("------------------------------------------------------------");
    }

    /**
     * 화면 제목을 "==== [제목] ====" 형태로 출력
     */
    public static void printTitle(String title) {
        System.out.println("================ [" + title + "] ================");
    }

    /**
     * 처리 결과 한 줄을 출력한다. 다음 화면으로 넘어가며 화면을 지워도 새 화면 맨 위에 다시 보인다.
     */
    public static void printResult(String line) {
        System.out.println(line);
        RESULT_LINES.add(line);
    }

    public static void printlnSuccess(String message) {
        printResult("=> [완료] " + message);
    }

    public static void printlnError(String message) {
        printResult("=> [실패] " + message);
    }

    public static void printlnCancel(String message) {
        printResult("=> [취소] " + message);
    }
}
