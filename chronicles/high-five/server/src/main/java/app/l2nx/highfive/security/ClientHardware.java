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
package app.l2nx.highfive.security;

import java.util.regex.Pattern;
import lombok.Builder;

/**
 * What a client has reported of the computer it runs on, as far as game masters look at it.
 *
 * @param cpuName {@code null} when the client names none, as the other names
 */
@Builder(toBuilder = true)
public record ClientHardware(
        String macAddress,
        int windowsPlatformId,
        int windowsMajorVersion,
        int windowsMinorVersion,
        int windowsBuildNumber,
        String cpuName,
        int cpuSpeed,
        int cpuCoreCount,
        String vgaName,
        String vgaDriverVersion) {
    private static final Pattern MAC_ADDRESS = Pattern.compile("[0-9A-Za-z:-]{1,32}");

    /** One word: punishments are kept under it, and the commands of game masters carry it as one argument. */
    public static boolean isMacAddress(String text) {
        return MAC_ADDRESS.matcher(text).matches();
    }
}
