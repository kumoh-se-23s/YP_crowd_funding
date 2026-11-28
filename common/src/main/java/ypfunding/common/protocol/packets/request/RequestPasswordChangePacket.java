package ypfunding.common.protocol.packets.request;

import lombok.Getter;
import lombok.Setter;
import ypfunding.common.protocol.PacketIO;
import ypfunding.common.protocol.packets.RequestPacket;

import java.nio.ByteBuffer;

@Getter @Setter
// 비밀번호 변경 요청 [REQUEST 0x05]
public class RequestPasswordChangePacket implements RequestPacket {

    private String currentPassword;
    private String newPassword;

    @Override
    public void encode(ByteBuffer out) {
        PacketIO.putString(out, currentPassword);
        PacketIO.putString(out, newPassword);
    }

    @Override
    public void decode(ByteBuffer in) {
        currentPassword = PacketIO.getString(in);
        newPassword = PacketIO.getString(in);
    }
}
