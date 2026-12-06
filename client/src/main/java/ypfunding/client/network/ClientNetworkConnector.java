package ypfunding.client.network;

import ypfunding.common.protocol.packets.Packet;

import java.io.IOException;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

public interface ClientNetworkConnector extends AutoCloseable{

    <S extends Packet, R extends Packet> R sendAndWaitReply(S packetToSend, Class<R> packetToReceiveClass) throws TimeoutException;

    Packet request(Packet packetToSend) throws TimeoutException;

    // 응답 대기 시간 직접 지정 (이미지 업로드처럼 오래 걸리는 요청)
    Packet request(Packet packetToSend, long timeoutMs) throws TimeoutException;

    // 보내지 않고 다음 패킷 대기 (이미지 다운로드의 두 번째 조각부터)
    Packet receive() throws TimeoutException;
    void sendPacket(Packet packet);

    void start();
    @Override
    void close() throws IOException;

    void pause(Consumer<String> consoleInput);
}
