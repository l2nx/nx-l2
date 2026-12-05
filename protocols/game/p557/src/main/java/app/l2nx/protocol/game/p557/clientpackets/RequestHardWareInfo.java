/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.Wire;
import app.l2nx.protocol.game.p557.OptionalText;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * A text the client sends empty is {@code null}. {@link #MAX_TEXT} is unsourced, set far above any captured machine
 * name.
 *
 * @param macAddress named so by the server sources; the stock client's value is not shaped like a MAC address
 */
@Builder(toBuilder = true)
public record RequestHardWareInfo(
        String macAddress,
        int windowsPlatformId,
        int windowsMajorVersion,
        int windowsMinorVersion,
        int windowsBuildNumber,
        int directxVersion,
        int directxRevision,
        String cpuName,
        int cpuSpeed,
        int cpuCoreCount,
        int unknown1,
        int unknown2,
        int unknown3,
        int unknown4,
        int unknown5,
        int unknown6,
        int unknown7,
        int unknown8,
        String vgaName,
        String vgaDriverVersion)
        implements GameClientPacket {
    public static final int MAX_TEXT = 256;

    public RequestHardWareInfo {
        OptionalText.requireNotEmpty(macAddress, "macAddress");
        OptionalText.requireNotEmpty(cpuName, "cpuName");
        OptionalText.requireNotEmpty(vgaName, "vgaName");
        OptionalText.requireNotEmpty(vgaDriverVersion, "vgaDriverVersion");
    }

    public static RequestHardWareInfo decode(ByteBuf body) {
        return Bodies.parse(
                "RequestHardWareInfo",
                body,
                in -> RequestHardWareInfo.builder()
                        .macAddress(OptionalText.read(in, MAX_TEXT))
                        .windowsPlatformId(in.readIntLE())
                        .windowsMajorVersion(in.readIntLE())
                        .windowsMinorVersion(in.readIntLE())
                        .windowsBuildNumber(in.readIntLE())
                        .directxVersion(in.readIntLE())
                        .directxRevision(in.readIntLE())
                        .cpuName(OptionalText.read(in, MAX_TEXT))
                        .cpuSpeed(in.readIntLE())
                        .cpuCoreCount(in.readIntLE())
                        .unknown1(in.readIntLE())
                        .unknown2(in.readIntLE())
                        .unknown3(in.readIntLE())
                        .unknown4(in.readIntLE())
                        .unknown5(in.readIntLE())
                        .unknown6(in.readIntLE())
                        .unknown7(in.readIntLE())
                        .unknown8(in.readIntLE())
                        .vgaName(OptionalText.read(in, MAX_TEXT))
                        .vgaDriverVersion(OptionalText.read(in, MAX_TEXT))
                        .build());
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_USER_HARDWARE_INFO.write(out);
        Wire.writeString(out, macAddress);
        out.writeIntLE(windowsPlatformId);
        out.writeIntLE(windowsMajorVersion);
        out.writeIntLE(windowsMinorVersion);
        out.writeIntLE(windowsBuildNumber);
        out.writeIntLE(directxVersion);
        out.writeIntLE(directxRevision);
        Wire.writeString(out, cpuName);
        out.writeIntLE(cpuSpeed);
        out.writeIntLE(cpuCoreCount);
        out.writeIntLE(unknown1);
        out.writeIntLE(unknown2);
        out.writeIntLE(unknown3);
        out.writeIntLE(unknown4);
        out.writeIntLE(unknown5);
        out.writeIntLE(unknown6);
        out.writeIntLE(unknown7);
        out.writeIntLE(unknown8);
        Wire.writeString(out, vgaName);
        Wire.writeString(out, vgaDriverVersion);
    }

    /** Prints none of the machine's values. */
    @Override
    public String toString() {
        return "RequestHardWareInfo[]";
    }
}
