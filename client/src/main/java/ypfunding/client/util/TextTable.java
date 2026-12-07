package ypfunding.client.util;

import java.util.ArrayList;
import java.util.List;

//콘솔 표 자동 패딩 출력기
public class TextTable {

    private static final String SEPARATOR = " | ";

    private final String[] headers;
    private final boolean[] rightAligned;
    private final List<String[]> rows = new ArrayList<>();

    public TextTable(String... headers) {
        this.headers = headers;
        this.rightAligned = new boolean[headers.length];
    }

    // 오른쪽 정렬할 칸 번호(0부터)
    public TextTable alignRight(int... columns) {
        for (int c : columns) {
            rightAligned[c] = true;
        }
        return this;
    }

    public TextTable addRow(Object... values) {
        String[] row = new String[headers.length];
        for (int i = 0; i < headers.length; i++) {
            Object v = i < values.length ? values[i] : null;
            row[i] = v == null ? "-" : safeCell(v.toString());
        }
        rows.add(row);
        return this;
    }

    private static String safeCell(String text) {
        return text.replace('\u00B7', '/').replace('\u2022', '/');
    }

    public boolean isEmpty() {
        return rows.isEmpty();
    }

    public void print() {
        int[] widths = new int[headers.length];
        for (int i = 0; i < headers.length; i++) {
            widths[i] = ConsoleIO.displayWidth(headers[i]);
        }
        for (String[] row : rows) {
            for (int i = 0; i < row.length; i++) {
                widths[i] = Math.max(widths[i], ConsoleIO.displayWidth(row[i]));
            }
        }

        String headerLine = line(headers, widths);
        System.out.println(headerLine);
        System.out.println(" " + "-".repeat(Math.max(1, ConsoleIO.displayWidth(headerLine) - 1)));
        for (String[] row : rows) {
            System.out.println(line(row, widths));
        }
    }

    private String line(String[] cells, int[] widths) {
        StringBuilder sb = new StringBuilder(" ");
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                sb.append(SEPARATOR);
            }
            boolean last = i == cells.length - 1;
            if (rightAligned[i]) {
                sb.append(ConsoleIO.padLeft(cells[i], widths[i]));
            } else if (last) {
                sb.append(cells[i]); // 마지막 칸은 뒤에 공백 X
            } else {
                sb.append(ConsoleIO.padRight(cells[i], widths[i]));
            }
        }
        return sb.toString();
    }
}
