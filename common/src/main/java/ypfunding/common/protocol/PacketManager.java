package ypfunding.common.protocol;

import ypfunding.common.constant.NetworkConstants;
import ypfunding.common.protocol.packets.*;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.nio.BufferOverflowException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class PacketManager {

    private static final int HEADER_SIZE = 7; // type(1) + subType(1) + length(2) + seq(2) + hasMore(1)
    private static final int MAX_PAYLOAD_SIZE = NetworkConstants.MAX_BUFFER_SIZE - HEADER_SIZE;
    private static final int MAX_TOTAL_PACKET_SIZE = 1024 * 1024 * 4; // 분할 전송 허용 최대 크기 (필요에 맞게 조정)

    public static final PacketType[] ALL_PACKET_TYPES = PacketType.values();
    public static final RequestPackets[] ALL_REQUEST_PACKETS = RequestPackets.values();
    public static final ResponsePackets[] ALL_RESPONSE_PACKETS = ResponsePackets.values();
    public static final ResultPackets[] ALL_RESULT_PACKETS = ResultPackets.values();
    public static final Map<Class<? extends Packet>, Constructor<? extends Packet>> PKT_CONSTRUCTORS = new HashMap<>();
    public static final Map<Class<? extends Packet>, Function<Constructor<? extends Packet>, Packet>> PKT_GENERATORS = new HashMap<>();
    public static final Map<Class<? extends Packet>, RequestPackets> PKT_TO_REQUESTS_MAP = new HashMap<>();
    public static final Map<Class<? extends Packet>, ResponsePackets> PKT_TO_RESPONSE_MAP = new HashMap<>();
    public static final Map<Class<? extends Packet>, ResultPackets> PKT_TO_RESULT_MAP = new HashMap<>();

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

    private static void fillHeader(ByteBuffer out, Packet packet, int payloadLength, int sequenceNumber, int maxSequenceNumber) {
        out.put((byte) packet.getType().ordinal()); // request type

        switch (packet) {
            case RequestPacket _ -> out.put((byte) PKT_TO_REQUESTS_MAP.get(packet.getClass()).ordinal());
            case ResponsePacket _ -> out.put((byte) PKT_TO_RESPONSE_MAP.get(packet.getClass()).ordinal());
            case ResultPacket _ -> out.put((byte) PKT_TO_RESULT_MAP.get(packet.getClass()).ordinal());
            default -> throw new IllegalStateException("Invalid packet type: " + packet.getClass());
        }

        out.putShort((short) payloadLength); // 이번 청크의 페이로드 길이
        out.putShort((short) sequenceNumber); // 정렬용 sequence number (0부터 시작)
        out.put((byte) (sequenceNumber == maxSequenceNumber ? 0 : 1)); // 1: 다음 패킷 있음, 0: 마지막 패킷
    }

    /**
     * 전체 페이로드를 인코딩 (버퍼가 부족하면 2배씩 확장)
     */
    private static ByteBuffer encodePayload(Packet packet) throws IOException {
        int capacity = MAX_PAYLOAD_SIZE;
        while (true) {
            ByteBuffer payload = ByteBuffer.allocate(capacity);
            try {
                packet.encode(payload);
                payload.flip();
                return payload;
            } catch (BufferOverflowException e) {
                if (capacity >= MAX_TOTAL_PACKET_SIZE) {
                    throw new IOException("Packet exceeds max allowed size: " + MAX_TOTAL_PACKET_SIZE, e);
                }
                capacity = Math.min(capacity * 2, MAX_TOTAL_PACKET_SIZE);
            }
        }
    }

    public static List<ByteBuffer> muxParted(Packet packet) throws IOException {
        ByteBuffer payload = encodePayload(packet);
        int totalLength = payload.remaining();

        // 페이로드가 0바이트여도 헤더만 담긴 패킷 1개는 생성
        int totalChunks = Math.max(1, (totalLength + MAX_PAYLOAD_SIZE - 1) / MAX_PAYLOAD_SIZE);
        int maxSequenceNumber = totalChunks - 1;

        if (maxSequenceNumber > Short.MAX_VALUE) {
            throw new IOException("Too many chunks: " + totalChunks);
        }

        List<ByteBuffer> list = new ArrayList<>(totalChunks);

        for (int seq = 0; seq < totalChunks; seq++) {
            int offset = seq * MAX_PAYLOAD_SIZE;
            int chunkSize = Math.min(MAX_PAYLOAD_SIZE, totalLength - offset);

            ByteBuffer chunk = ByteBuffer.allocate(HEADER_SIZE + chunkSize);
            fillHeader(chunk, packet, chunkSize, seq, maxSequenceNumber);

            if (chunkSize > 0) {
                chunk.put(payload.slice(offset, chunkSize));
            }

            chunk.flip();
            PacketLogger.logSend(packet, chunk);
            list.add(chunk);
        }

        return list;
    }

    public static ByteBuffer mux(Packet packet) throws IOException {
        ByteBuffer out = ByteBuffer.allocate(NetworkConstants.MAX_BUFFER_SIZE);
        fillHeader(out, packet, 0, 0, 0);
        int payloadStart = out.position();

        try {
            packet.encode(out);
        } catch (BufferOverflowException e) {
            throw new IOException("Packet too large", e);
        }

        int payloadLength = out.position() - payloadStart;
        out.putShort(2, (short) payloadLength);
        out.flip();

        PacketLogger.logSend(packet, out);
        return out;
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

    public static RawPacketTemp demux(PacketDemuxer demuxer, ByteBuffer buffer) {
        return demuxer.demux(buffer);
    }

    public static List<RawPacketTemp> demuxAll(PacketDemuxer demuxer, ByteBuffer buffer) {
        List<RawPacketTemp> result = new ArrayList<>();
        RawPacketTemp raw;
        while ((raw = demuxer.demux(buffer)) != null) {
            result.add(raw);
        }
        buffer.compact(); // 모든 파싱이 끝난 뒤 쓰기 모드로 전환
        return result;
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
