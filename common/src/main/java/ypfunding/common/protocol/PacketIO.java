package ypfunding.common.protocol;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * 패킷 DATA 공통 인코딩 도우미. 모든 패킷이 같은 규칙으로 쓰고 읽도록 여기 모아 둔다.
 * - 숫자 : ByteBuffer 기본(빅엔디안) putInt / putLong 그대로 사용
 * - 문자열 : 바이트 길이 int(4) + UTF-8 바이트. null 은 길이 -1
 * - 불리언 : 1바이트 (1 = true, 0 = false)
 * - enum : 이름 문자열 (Java 직렬화 금지 규칙에 따라 name() 으로 전송)
 */
public final class PacketIO {

    private PacketIO() {
    }

    public static void putString(ByteBuffer out, String value) {
        if (value == null) {
            out.putInt(-1);
            return;
        }
        byte[] raw = value.getBytes(StandardCharsets.UTF_8);
        out.putInt(raw.length);
        out.put(raw);
    }

    public static String getString(ByteBuffer in) {
        int len = in.getInt();
        if (len == -1) {
            return null;
        }
        if (len < 0 || len > in.remaining()) {
            throw new IllegalArgumentException("잘못된 문자열 길이: " + len);
        }
        byte[] raw = new byte[len];
        in.get(raw);
        return new String(raw, StandardCharsets.UTF_8);
    }

    public static void putBoolean(ByteBuffer out, boolean value) {
        out.put((byte) (value ? 1 : 0));
    }

    public static boolean getBoolean(ByteBuffer in) {
        return in.get() != 0;
    }

    public static void putEnum(ByteBuffer out, Enum<?> value) {
        putString(out, value == null ? null : value.name());
    }

    public static <E extends Enum<E>> E getEnum(ByteBuffer in, Class<E> type) {
        String name = getString(in);
        return name == null ? null : Enum.valueOf(type, name);
    }
}
