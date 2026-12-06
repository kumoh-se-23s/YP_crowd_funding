package ypfunding.common.protocol.packets;

import java.util.Arrays;

// 분할 전송 조각 해석
public class SequentialPacketResolver {

    private final int maxTotalBytes;   //데이터 최대 크기
    private Integer id;                //첫 조각 id
    private int chunkSize = -1;        //첫 조각 최대 길이
    private int lastSeq = -1;          //마지막 조각 순서번호
    private int totalLen;              //마지막 조각 기준 전체 길이
    private int receivedCount;
    private byte[] data = new byte[0];
    private boolean[] received = new boolean[0];

    public SequentialPacketResolver(int maxTotalBytes) {
        this.maxTotalBytes = maxTotalBytes;
    }

    public void receive(SequentialPacket packet) {
        int seq = packet.getSequenceNum();
        int size = packet.getMaxSeqLen();
        int len = packet.getData().length;

        if (id == null) {
            id = packet.getId();
            chunkSize = size;
        } else if (id != packet.getId()) {
            throw new IllegalStateException("조각 id 불일치: " + packet.getId());
        } else if (chunkSize != size) {
            throw new IllegalStateException("조각 최대 길이 불일치: " + size);
        }
        if (seq < 0 || size <= 0 || len > size) {
            throw new IllegalStateException("잘못된 조각 정보: seq=" + seq + ", size=" + size + ", len=" + len);
        }
        if (!packet.isLast() && len != size) {
            throw new IllegalStateException("중간 조각이 가득 차 있지 않음: seq=" + seq);   // 빈틈 방지
        }
        if (lastSeq != -1 && seq > lastSeq) {
            throw new IllegalStateException("마지막 조각 뒤의 조각: seq=" + seq);
        }

        long end = (long) seq * size + len;   // int 넘침 방지
        if (end > maxTotalBytes) {
            throw new IllegalStateException("최대 크기(" + maxTotalBytes + "바이트) 초과");
        }

        if (packet.isLast()) {
            if (lastSeq != -1) {
                throw new IllegalStateException("마지막 조각 중복");
            }
            for (int i = seq + 1; i < received.length; i++) {
                if (received[i]) throw new IllegalStateException("마지막 조각 뒤의 조각: seq=" + i);
            }
            lastSeq = seq;
            totalLen = (int) end;
        }

        ensureCapacity((int) end, seq + 1);
        if (received[seq]) {
            throw new IllegalStateException("중복 조각: seq=" + seq);
        }
        received[seq] = true;
        System.arraycopy(packet.getData(), 0, data, seq * size, len);
        receivedCount++;
    }

    public boolean isFullyReceived() {
        return lastSeq != -1 && receivedCount == lastSeq + 1;
    }

    // 복원된 데이터 (정확히 전체 길이만큼)
    public byte[] merge() {
        if (!isFullyReceived()) {
            throw new IllegalStateException("아직 모든 조각을 받지 못했습니다.");
        }
        return Arrays.copyOf(data, totalLen);
    }

    // 필요할 때만 두 배씩 늘림 (최대 크기 이하)
    private void ensureCapacity(int bytes, int count) {
        if (bytes > data.length) {
            data = Arrays.copyOf(data, Math.max(bytes, Math.min(maxTotalBytes, data.length * 2)));
        }
        if (count > received.length) {
            received = Arrays.copyOf(received, Math.max(count, received.length * 2));
        }
    }
}
