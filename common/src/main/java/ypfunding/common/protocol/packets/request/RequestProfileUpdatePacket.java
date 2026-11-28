package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;


@Getter @Setter
// 개인 정보 수정 요청 [REQUEST 0x04]
public class RequestProfileUpdatePacket implements RequestPacket {

    private String name;
    private String address;

    @Override
    public void encode(ByteBuffer out) {
        PacketIO.putString(out, name);
        PacketIO.putString(out, address);
    }

    @Override
    public void decode(ByteBuffer in) {
        name = PacketIO.getString(in);
        address = PacketIO.getString(in);
    }
}
