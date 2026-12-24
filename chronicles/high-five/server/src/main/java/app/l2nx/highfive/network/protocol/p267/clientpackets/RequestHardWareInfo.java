/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.security.ClientHardware;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

/**
 * @author Mobius
 */
@Slf4j
public class RequestHardWareInfo extends ClientPacket {
    private static final int MAX_NAME = 128;

    private String macAddress;
    private int windowsPlatformId;
    private int windowsMajorVersion;
    private int windowsMinorVersion;
    private int windowsBuildNumber;
    private String cpuName;
    private int cpuSpeed;
    private int cpuCoreCount;
    private String vgaName;
    private String vgaDriverVersion;

    @Override
    protected void readImpl() {
        macAddress = readString();
        windowsPlatformId = readInt();
        windowsMajorVersion = readInt();
        windowsMinorVersion = readInt();
        windowsBuildNumber = readInt();
        readInt(); // directxVersion
        readInt(); // directxRevision
        readBytes(16);
        cpuName = StringUtils.truncate(StringUtils.trimToNull(readString()), MAX_NAME);
        cpuSpeed = readInt();
        cpuCoreCount = readByte();
        readInt();
        readInt(); // vgaCount
        readInt(); // vgaPcxSpeed
        readInt(); // physMemorySlot1
        readInt(); // physMemorySlot2
        readInt(); // physMemorySlot3
        readByte();
        readInt(); // videoMemory
        readInt();
        readShort(); // vgaVersion
        vgaName = StringUtils.truncate(StringUtils.trimToNull(readString()), MAX_NAME);
        vgaDriverVersion = StringUtils.truncate(StringUtils.trimToNull(readString()), MAX_NAME);
    }

    @Override
    protected void runImpl() {
        if (!ClientHardware.isMacAddress(macAddress)) {
            log.debug("{} reported a MAC address that is none, its hardware is unknown", getClient());
            return;
        }

        getClient()
                .reportHardware(new ClientHardware(
                        macAddress,
                        windowsPlatformId,
                        windowsMajorVersion,
                        windowsMinorVersion,
                        windowsBuildNumber,
                        cpuName,
                        cpuSpeed,
                        cpuCoreCount,
                        vgaName,
                        vgaDriverVersion));

        // Here and not only at the entry: that check is off unless the server asks for hardware.
        if (getClient().isPunishedByHardware(PunishmentType.BAN)) {
            // The usual way out, which waits for a fight to end: a banned address must not be an escape from one.
            getClient().port().emitAndClose(WorldLeft.INSTANCE);
        }
    }
}
