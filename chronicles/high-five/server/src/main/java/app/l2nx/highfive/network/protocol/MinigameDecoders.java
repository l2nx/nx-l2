/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.minigame.command.ChangeBlockCheckerEntry;
import app.l2nx.highfive.minigame.command.ShowEventRanking;
import app.l2nx.highfive.minigame.command.VoteForBlockChecker;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;

public final class MinigameDecoders {
    private MinigameDecoders() {}

    public static Object changeEntry(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExCubeGameChangeTeam", frame, in -> {
            final int arena = arena(in);
            final int team = in.readIntLE();
            return switch (team) {
                case 0, 1 -> new ChangeBlockCheckerEntry(arena, false);
                case -1 -> new ChangeBlockCheckerEntry(arena, true);
                default -> throw new PacketDecodeException("The team " + team + " of the Block Checker");
            };
        });
    }

    public static Object vote(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestExCubeGameReadyAnswer", frame, in -> new VoteForBlockChecker(arena(in), in.readIntLE() == 1));
    }

    /** One more number follows, its meaning is not known. */
    public static Object ranking(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("BrEventRankerList", frame, in -> new ShowEventRanking(in.readIntLE(), in.readIntLE()));
    }

    /** The client counts the arenas from -1. */
    private static int arena(ByteBuf in) {
        return in.readIntLE() + 1;
    }
}
