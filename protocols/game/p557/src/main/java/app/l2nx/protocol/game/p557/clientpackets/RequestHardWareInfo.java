/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.Wire;
import app.l2nx.protocol.game.p557.OptionalText;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.Objects;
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
        byte[] unknown1,
        String cpuName,
        int cpuSpeed,
        int cpuCoreCount,
        int unknown2,
        int vgaCount,
        int vgaPcxSpeed,
        int physMemorySlot1,
        int physMemorySlot2,
        int physMemorySlot3,
        int unknown3,
        int videoMemory,
        int unknown4,
        int vgaVersion,
        String vgaName,
        String vgaDriverVersion)
        implements GameClientPacket {
    public static final int MAX_TEXT = 256;

    public static final int UNKNOWN1_BYTES = 16;

    public RequestHardWareInfo {
        OptionalText.requireNotEmpty(macAddress, "macAddress");
        OptionalText.requireNotEmpty(cpuName, "cpuName");
        OptionalText.requireNotEmpty(vgaName, "vgaName");
        OptionalText.requireNotEmpty(vgaDriverVersion, "vgaDriverVersion");
        Objects.requireNonNull(unknown1, "unknown1");
        if (unknown1.length != UNKNOWN1_BYTES) {
            throw new IllegalArgumentException("unknown1 has " + UNKNOWN1_BYTES + " bytes, not " + unknown1.length);
        }
        unknown1 = unknown1.clone();
    }

    public static RequestHardWareInfo decode(ByteBuf body) {
        return Bodies.parse("RequestHardWareInfo", body, in -> {
            final RequestHardWareInfoBuilder packet = RequestHardWareInfo.builder()
                    .macAddress(OptionalText.read(in, MAX_TEXT))
                    .windowsPlatformId(in.readIntLE())
                    .windowsMajorVersion(in.readIntLE())
                    .windowsMinorVersion(in.readIntLE())
                    .windowsBuildNumber(in.readIntLE())
                    .directxVersion(in.readIntLE())
                    .directxRevision(in.readIntLE());
            final byte[] unknown1 = new byte[UNKNOWN1_BYTES];
            in.readBytes(unknown1);
            return packet.unknown1(unknown1)
                    .cpuName(OptionalText.read(in, MAX_TEXT))
                    .cpuSpeed(in.readIntLE())
                    .cpuCoreCount(in.readUnsignedByte())
                    .unknown2(in.readIntLE())
                    .vgaCount(in.readIntLE())
                    .vgaPcxSpeed(in.readIntLE())
                    .physMemorySlot1(in.readIntLE())
                    .physMemorySlot2(in.readIntLE())
                    .physMemorySlot3(in.readIntLE())
                    .unknown3(in.readUnsignedByte())
                    .videoMemory(in.readIntLE())
                    .unknown4(in.readIntLE())
                    .vgaVersion(in.readUnsignedShortLE())
                    .vgaName(OptionalText.read(in, MAX_TEXT))
                    .vgaDriverVersion(OptionalText.read(in, MAX_TEXT))
                    .build();
        });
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
        out.writeBytes(unknown1);
        Wire.writeString(out, cpuName);
        out.writeIntLE(cpuSpeed);
        out.writeByte(cpuCoreCount);
        out.writeIntLE(unknown2);
        out.writeIntLE(vgaCount);
        out.writeIntLE(vgaPcxSpeed);
        out.writeIntLE(physMemorySlot1);
        out.writeIntLE(physMemorySlot2);
        out.writeIntLE(physMemorySlot3);
        out.writeByte(unknown3);
        out.writeIntLE(videoMemory);
        out.writeIntLE(unknown4);
        out.writeShortLE(vgaVersion);
        Wire.writeString(out, vgaName);
        Wire.writeString(out, vgaDriverVersion);
    }

    @Override
    public byte[] unknown1() {
        return unknown1.clone();
    }

    @Override
    public boolean equals(Object other) {
        return (other instanceof RequestHardWareInfo that)
                && Objects.equals(macAddress, that.macAddress)
                && (windowsPlatformId == that.windowsPlatformId)
                && (windowsMajorVersion == that.windowsMajorVersion)
                && (windowsMinorVersion == that.windowsMinorVersion)
                && (windowsBuildNumber == that.windowsBuildNumber)
                && (directxVersion == that.directxVersion)
                && (directxRevision == that.directxRevision)
                && Arrays.equals(unknown1, that.unknown1)
                && Objects.equals(cpuName, that.cpuName)
                && (cpuSpeed == that.cpuSpeed)
                && (cpuCoreCount == that.cpuCoreCount)
                && (unknown2 == that.unknown2)
                && (vgaCount == that.vgaCount)
                && (vgaPcxSpeed == that.vgaPcxSpeed)
                && (physMemorySlot1 == that.physMemorySlot1)
                && (physMemorySlot2 == that.physMemorySlot2)
                && (physMemorySlot3 == that.physMemorySlot3)
                && (unknown3 == that.unknown3)
                && (videoMemory == that.videoMemory)
                && (unknown4 == that.unknown4)
                && (vgaVersion == that.vgaVersion)
                && Objects.equals(vgaName, that.vgaName)
                && Objects.equals(vgaDriverVersion, that.vgaDriverVersion);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                macAddress,
                windowsPlatformId,
                windowsMajorVersion,
                windowsMinorVersion,
                windowsBuildNumber,
                directxVersion,
                directxRevision,
                Arrays.hashCode(unknown1),
                cpuName,
                cpuSpeed,
                cpuCoreCount,
                unknown2,
                vgaCount,
                vgaPcxSpeed,
                physMemorySlot1,
                physMemorySlot2,
                physMemorySlot3,
                unknown3,
                videoMemory,
                unknown4,
                vgaVersion,
                vgaName,
                vgaDriverVersion);
    }

    /** Prints none of the machine's values. */
    @Override
    public String toString() {
        return "RequestHardWareInfo[]";
    }
}
