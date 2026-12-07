package ypfunding.server.network;

import ypfunding.common.dto.ImageDTO;
import ypfunding.common.protocol.ImageTransfer;
import ypfunding.common.protocol.packets.SequentialPacketResolver;
import ypfunding.common.protocol.packets.request.RequestImageChunkPacket;
import ypfunding.server.exception.BusinessException;

import java.util.HashMap;
import java.util.Map;

// 연결별 리워드 이미지 업로드 보관함
// 같은 연결의 요청은 순서대로 하나씩 처리, 동기화 불필요
// 조각 단계의 오류는 응답하지 않고 기록 → 등록·재신청 요청의 FAILED 사유로 전달
public class ImageUploads {

    private static final int MAX_IMAGES = 20;   // 한 번에 보관하는 이미지 수 상한

    private final Map<Integer, SequentialPacketResolver> receiving = new HashMap<>();   // 받는 중 (id = 리워드 순번)
    private final Map<Integer, ImageDTO> completed = new HashMap<>();                   // 다 받은 이미지
    private String error;                                                                // 첫 오류 (있으면 이후 조각은 버림)

    public void receive(RequestImageChunkPacket chunk) {
        if (error != null) {
            return;
        }
        try {
            int id = chunk.getId();
            if (completed.containsKey(id)) {
                throw new IllegalStateException("같은 리워드의 이미지가 이미 수신됨: " + id);
            }
            SequentialPacketResolver resolver = receiving.get(id);
            if (resolver == null) {
                if (receiving.size() + completed.size() >= MAX_IMAGES) {
                    throw new IllegalStateException("이미지는 최대 " + MAX_IMAGES + "장까지 보낼 수 있습니다.");
                }
                resolver = ImageTransfer.newResolver();
                receiving.put(id, resolver);
            }
            resolver.receive(chunk);
            if (resolver.isFullyReceived()) {
                receiving.remove(id);
                completed.put(id, ImageTransfer.unpack(resolver.merge()));
            }
        } catch (RuntimeException e) {
            error = "이미지 업로드에 실패했습니다. 다시 시도해 주세요. (원인: " + e.getMessage() + ")";
            receiving.clear();
            completed.clear();
        }
    }

    // 등록·재신청에서 호출. 받은 이미지(리워드 순번 → 이미지)를 꺼내고 보관함은 비움
    public Map<Integer, ImageDTO> takeAll() {
        try {
            if (error != null) {
                throw new BusinessException(error);
            }
            if (!receiving.isEmpty()) {
                throw new BusinessException("이미지 업로드가 끝나지 않았습니다. 다시 시도해 주세요.");
            }
            return new HashMap<>(completed);
        } finally {
            clear();
        }
    }

    public void clear() {
        receiving.clear();
        completed.clear();
        error = null;
    }
}
