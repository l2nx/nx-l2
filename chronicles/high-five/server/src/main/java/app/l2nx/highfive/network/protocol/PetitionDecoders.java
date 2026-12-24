/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.petition.command.CancelPetition;
import app.l2nx.highfive.petition.command.ListGameMasters;
import app.l2nx.highfive.petition.command.RatePetition;
import app.l2nx.highfive.petition.command.SubmitPetition;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import org.apache.commons.lang3.StringUtils;

public final class PetitionDecoders {
    private PetitionDecoders() {}

    public static Object submit(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPetition", frame, in -> new SubmitPetition(Wire.readString(in), in.readIntLE()));
    }

    public static Object cancel(ByteBuf frame, GameConnection connection) {
        return CancelPetition.INSTANCE;
    }

    public static Object rate(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPetitionFeedback", frame, in -> {
            in.skipBytes(Integer.BYTES);
            return new RatePetition(in.readIntLE(), StringUtils.trimToNull(Wire.readString(in)));
        });
    }

    public static Object listGameMasters(ByteBuf frame, GameConnection connection) {
        return ListGameMasters.INSTANCE;
    }
}
