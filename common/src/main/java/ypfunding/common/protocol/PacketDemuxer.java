package ypfunding.common.protocol;

import ypfunding.common.protocol.packets.Packet;
import ypfunding.common.protocol.packets.PacketType;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

import static ypfunding.common.protocol.PacketManager.*;

public class PacketDemuxer {

    private static final int HEADER_SIZE = 7; // type(1) + code(1) + length(2) + seq(2) + hasMore(1)

    private record PartedKey(PacketType type, int packetCode) {}

    // 현재 연결에서 조립 중인 분할 패킷 저장소
    private final Map<PartedKey, PacketAssembler> assemblers = new HashMap<>();

    public RawPacketTemp demux(ByteBuffer buffer) {
        while (true) {
            if (buffer.remaining() < HEADER_SIZE) {
                return null;
            }

            int startPos = buffer.position();

            int packetTypeNum = Byte.toUnsignedInt(buffer.get());
            if (packetTypeNum >= ALL_PACKET_TYPES.length) {
                throw new IllegalStateException("Invalid packet type: " + packetTypeNum);
            }

            int packetCode = Byte.toUnsignedInt(buffer.get());
            int payloadLen = Short.toUnsignedInt(buffer.getShort());
            int sequenceNumber = Short.toUnsignedInt(buffer.getShort());
            int hasMoreFlag = Byte.toUnsignedInt(buffer.get());

            if (hasMoreFlag != 0 && hasMoreFlag != 1) {
                throw new IllegalStateException("Invalid hasMore flag: " + hasMoreFlag);
            }

            // 이번 청크의 페이로드가 아직 다 도착하지 않았으면 위치 복구 후 대기
            if (buffer.remaining() < payloadLen) {
                buffer.position(startPos);
                return null;
            }

            PacketType packetType = ALL_PACKET_TYPES[packetTypeNum];
            Class<? extends Packet> packetClass = resolvePacketClass(packetType, packetCode);

            byte[] chunkPayload = new byte[payloadLen];
            buffer.get(chunkPayload);

            boolean hasMore = (hasMoreFlag == 1);

            // 1. 분할되지 않은 단일 패킷 (Fast-Path)
            if (sequenceNumber == 0 && !hasMore) {
                RawPacketTemp raw = new RawPacketTemp(packetType, packetCode, packetClass, ByteBuffer.wrap(chunkPayload));
                PacketLogger.logReceive(raw);
                return raw;
            }

            // 2. 분할 패킷 누적 및 sequenceNumber 순 재조립
            PartedKey key = new PartedKey(packetType, packetCode);
            PacketAssembler assembler = assemblers.computeIfAbsent(key, _ -> new PacketAssembler());
            assembler.addChunk(sequenceNumber, chunkPayload, hasMore);

            if (assembler.isComplete()) {
                assemblers.remove(key);
                ByteBuffer mergedPayload = assembler.assemble();
                RawPacketTemp raw = new RawPacketTemp(packetType, packetCode, packetClass, mergedPayload);
                PacketLogger.logReceive(raw);
                return raw;
            }

            // 아직 조립 미완성이면, 현재 buffer에 이어서 들어와 있을 다음 청크를 바로 계속 읽음
        }
    }

    /**
     * 연결 종료 시 미완성 버퍼 정리
     */
    public void clear() {
        assemblers.clear();
    }

    private static Class<? extends Packet> resolvePacketClass(PacketType type, int packetCode) {
        return switch (type) {
            case REQUEST -> {
                if (packetCode >= ALL_REQUEST_PACKETS.length) {
                    throw new IllegalStateException("Invalid request number: " + packetCode);
                }
                yield ALL_REQUEST_PACKETS[packetCode].getPacketClass();
            }
            case RESPONSE -> {
                if (packetCode >= ALL_RESPONSE_PACKETS.length) {
                    throw new IllegalStateException("Invalid response number: " + packetCode);
                }
                yield ALL_RESPONSE_PACKETS[packetCode].getPacketClass();
            }
            case RESULT -> {
                if (packetCode >= ALL_RESULT_PACKETS.length) {
                    throw new IllegalStateException("Invalid result number: " + packetCode);
                }
                yield ALL_RESULT_PACKETS[packetCode].getPacketClass();
            }
        };
    }

    private static final class PacketAssembler {
        private final TreeMap<Integer, byte[]> chunks = new TreeMap<>();
        private int lastSequenceNumber = -1;
        private int totalLength = 0;

        void addChunk(int sequenceNumber, byte[] payload, boolean hasMore) {
            if (chunks.putIfAbsent(sequenceNumber, payload) == null) {
                totalLength += payload.length;
            }
            if (!hasMore) {
                lastSequenceNumber = sequenceNumber;
            }
        }

        boolean isComplete() {
            if (lastSequenceNumber < 0) {
                return false;
            }
            int expectedCount = lastSequenceNumber + 1;
            // 0부터 lastSequenceNumber까지 누락 없이 모두 도착했는지 검증
            return chunks.size() == expectedCount
                   && chunks.firstKey() == 0
                   && chunks.lastKey() == lastSequenceNumber;
        }

        ByteBuffer assemble() {
            ByteBuffer merged = ByteBuffer.allocate(totalLength);
            for (byte[] chunk : chunks.values()) {
                merged.put(chunk);
            }
            merged.flip();
            return merged;
        }
    }
}
