package ypfunding.common.protocol;

import ypfunding.common.constant.NetworkConstants;
import ypfunding.common.protocol.packets.*;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.nio.BufferOverflowException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public class PacketManager {


    private static final PacketType[] ALL_PACKET_TYPES = PacketType.values();
    private static final RequestPackets[] ALL_REQUEST_PACKETS = RequestPackets.values();
    private static final ResponsePackets[] ALL_RESPONSE_PACKETS = ResponsePackets.values();
    private static final ResultPackets[] ALL_RESULT_PACKETS = ResultPackets.values();
    private static final Map<Class<? extends Packet>, Constructor<? extends Packet>> PKT_CONSTRUCTORS = new HashMap<>();
    private static final Map<Class<? extends Packet>, Function<Constructor<? extends Packet>, Packet>> PKT_GENERATORS = new HashMap<>();
    private static final Map<Class<? extends Packet>, RequestPackets> PKT_TO_REQUESTS_MAP = new HashMap<>();
    private static final Map<Class<? extends Packet>, ResponsePackets> PKT_TO_RESPONSE_MAP = new HashMap<>();
    private static final Map<Class<? extends Packet>, ResultPackets> PKT_TO_RESULT_MAP = new HashMap<>();

    static {
        try {
            for (RequestPackets value : RequestPackets.values()) {
                PKT_TO_REQUESTS_MAP.put(value.getPacketClass(), value);
                PKT_CONSTRUCTORS.put(value.getPacketClass(), value.getPacketClass().getDeclaredConstructor());
                PKT_GENERATORS.put(value.getPacketClass(), PacketManager::constructPacket);
            }
            for (ResponsePackets value : ResponsePackets.values()) {
                PKT_TO_RESPONSE_MAP.put(value.getPacketClass(), value);
                PKT_CONSTRUCTORS.put(value.getPacketClass(), value.getPacketClass().getDeclaredConstructor());
                PKT_GENERATORS.put(value.getPacketClass(), PacketManager::constructPacket);
            }
            for (ResultPackets value : ResultPackets.values()) {
                PKT_TO_RESULT_MAP.put(value.getPacketClass(), value);
                PKT_CONSTRUCTORS.put(value.getPacketClass(), value.getPacketClass().getDeclaredConstructor());
                PKT_GENERATORS.put(value.getPacketClass(), PacketManager::constructPacket);
            }
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("Packet class does not have a default constructor", e);
        }
    }

    private PacketManager() {
    }

     //패킷 하나를 [TYPE(1) CODE(1) LENGTH(2) BODY] 바이트열로 변환
     //최대 크기 65,535바이트, 더 크면 SequentialPacket으로 쪼개서 제작
    public static ByteBuffer mux(Packet packet) throws IOException {
        // 헤더 + 최대 바디 크기만큼 확보
        ByteBuffer out = ByteBuffer.allocate(NetworkConstants.HEADER_SIZE + NetworkConstants.MAX_BODY_SIZE);

        out.put((byte) packet.getType().ordinal());   // TYPE
        out.put((byte) codeOf(packet));               // CODE
        out.putShort((short) 0);                      // LENGTH

        int bodyStart = out.position();
        try {
            packet.encode(out);
        } catch (BufferOverflowException e) {
            //바디 크기초과
            throw new IOException("바디가 최대 크기(" + NetworkConstants.MAX_BODY_SIZE + "바이트)를 초과: "
                    + packet.getClass().getSimpleName(), e);
        }
        int bodyLength = out.position() - bodyStart;

        out.putShort(2, (short) bodyLength);
        out.flip();

        //로깅
        PacketLogger.logSend(packet, out);

        return out;
    }

    // 패킷 클래스에서 CODE 뽑아서 반환
    private static int codeOf(Packet packet) {
        Enum<?> code = switch (packet) {
            case RequestPacket _ -> PKT_TO_REQUESTS_MAP.get(packet.getClass());
            case ResponsePacket _ -> PKT_TO_RESPONSE_MAP.get(packet.getClass());
            case ResultPacket _ -> PKT_TO_RESULT_MAP.get(packet.getClass());
            default -> throw new IllegalStateException("Invalid packet type: " + packet.getClass());
        };
        if (code == null) {
            //등록되지 않은 코드면 예외
            throw new IllegalStateException("등록되지 않은 패킷: " + packet.getClass().getSimpleName());
        }
        return code.ordinal();
    }

    private static RawPacketTemp demuxRequestPacket(int packetCode, int payloadLen, ByteBuffer buffer) {
        if (packetCode >= ALL_REQUEST_PACKETS.length) {
            throw new IllegalStateException("Invalid request number: " + packetCode);
        }

        byte[] payloadBuf = new byte[payloadLen];
        buffer.get(payloadBuf);
        return new RawPacketTemp(PacketType.REQUEST, packetCode, ALL_REQUEST_PACKETS[packetCode].getPacketClass(), ByteBuffer.wrap(payloadBuf));

    }

    private static RawPacketTemp demuxResponsePacket(int packetCode, int payloadLen, ByteBuffer buffer) {
        if (packetCode >= ALL_RESPONSE_PACKETS.length) {
            throw new IllegalStateException("Invalid request number: " + packetCode);
        }

        byte[] payloadBuf = new byte[payloadLen];
        buffer.get(payloadBuf);
        return new RawPacketTemp(PacketType.RESPONSE, packetCode, ALL_RESPONSE_PACKETS[packetCode].getPacketClass(), ByteBuffer.wrap(payloadBuf));

    }

    private static RawPacketTemp demuxResultPacket(int packetCode, int payloadLen, ByteBuffer buffer) {
        if (packetCode >= ALL_RESULT_PACKETS.length) {
            throw new IllegalStateException("Invalid request number: " + packetCode);
        }

        byte[] payloadBuf = new byte[payloadLen];
        buffer.get(payloadBuf);
        return new RawPacketTemp(PacketType.RESULT, packetCode, ALL_RESULT_PACKETS[packetCode].getPacketClass(), ByteBuffer.wrap(payloadBuf));

    }

    public static RawPacketTemp demux(ByteBuffer buffer) {
        int headerSize = NetworkConstants.PACKET_LEN_HEADER_SIZE + NetworkConstants.MESSAGE_TYPE_HEADER_SIZE;

        if (buffer.remaining() < headerSize) {
            return null;
        }
        int position = buffer.position();

        int packetTypeNum = Byte.toUnsignedInt(buffer.get());
        if (packetTypeNum >= ALL_PACKET_TYPES.length) {
            throw new IllegalStateException("Invalid packet type: " + packetTypeNum);
        }

        int packetCode = Byte.toUnsignedInt(buffer.get());
        int payloadLen = Short.toUnsignedInt(buffer.getShort());

        if (buffer.remaining() < payloadLen) {
            buffer.position(position);
            return null;
        }

        PacketType packetType = ALL_PACKET_TYPES[packetTypeNum];
        RawPacketTemp raw = switch (packetType) {
            case REQUEST -> demuxRequestPacket(packetCode, payloadLen, buffer);
            case RESPONSE -> demuxResponsePacket(packetCode, payloadLen, buffer);
            case RESULT -> demuxResultPacket(packetCode, payloadLen, buffer);
        };

        //로깅
        PacketLogger.logReceive(raw);
        return raw;
    }

    @SuppressWarnings("unchecked")
    public static <P extends Packet> P createPacket(Class<P> clazz) {
        return (P) PKT_GENERATORS.get(clazz).apply(PKT_CONSTRUCTORS.get(clazz));
    }

    public static <P extends Packet> P decodePacket(ByteBuffer buffer, Class<P> clazz) {
        P pkt = createPacket(clazz);
        try {
            pkt.decode(buffer);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to decode packet", e);
        }
        return pkt;
    }

    private static <P extends Packet> P constructPacket(Constructor<P> ctor) {
        try {
            return ctor.newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Packet class does not have a default constructor", e);
        }
    }

}
