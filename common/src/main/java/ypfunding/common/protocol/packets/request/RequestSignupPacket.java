package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

@Getter @Setter
// 회원가입 요청 [REQUEST 0x01]
public class RequestSignupPacket implements RequestPacket {

    private String loginId;
    private String password;
    private String name;
    private String address;

    @Override
    public void encode(ByteBuffer out) {
        PacketIO.putString(out, loginId);
        PacketIO.putString(out, password);
        PacketIO.putString(out, name);
        PacketIO.putString(out, address);
    }

    @Override
    public void decode(ByteBuffer in) {
        loginId = PacketIO.getString(in);
        password = PacketIO.getString(in);
        name = PacketIO.getString(in);
        address = PacketIO.getString(in);
    }
}
