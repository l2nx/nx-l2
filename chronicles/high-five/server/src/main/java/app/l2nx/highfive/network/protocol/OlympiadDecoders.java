/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.olympiad.command.LeaveOlympiadMatch;
import app.l2nx.highfive.olympiad.command.SetHeroWords;
import app.l2nx.highfive.olympiad.command.ShowOlympiadMatches;
import app.l2nx.highfive.teleport.command.LeaveObservation;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import org.apache.commons.lang3.StringUtils;

public final class OlympiadDecoders {
    private OlympiadDecoders() {}

    public static Object matches(ByteBuf frame, GameConnection connection) {
        return ShowOlympiadMatches.INSTANCE;
    }

    public static Object leaveMatch(ByteBuf frame, GameConnection connection) {
        return LeaveOlympiadMatch.INSTANCE;
    }

    public static Object leaveObservation(ByteBuf frame, GameConnection connection) {
        return LeaveObservation.INSTANCE;
    }

    public static Object heroWords(ByteBuf frame, GameConnection connection) {
        return new SetHeroWords(StringUtils.trimToNull(Wire.readString(frame)));
    }
}
