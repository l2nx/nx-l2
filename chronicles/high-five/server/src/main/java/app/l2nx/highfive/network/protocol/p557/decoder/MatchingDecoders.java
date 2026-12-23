/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.matching.RoomSearch;
import app.l2nx.highfive.matching.RoomSettings;
import app.l2nx.highfive.matching.command.AnswerPartyRoomInvitation;
import app.l2nx.highfive.matching.command.ChangePartyRoom;
import app.l2nx.highfive.matching.command.DismissPartyRoom;
import app.l2nx.highfive.matching.command.EnterAnyPartyRoom;
import app.l2nx.highfive.matching.command.EnterPartyRoom;
import app.l2nx.highfive.matching.command.InviteToPartyRoom;
import app.l2nx.highfive.matching.command.LeavePartyRoom;
import app.l2nx.highfive.matching.command.ListPartyRooms;
import app.l2nx.highfive.matching.command.ListPartySeekers;
import app.l2nx.highfive.matching.command.OpenPartyRoom;
import app.l2nx.highfive.matching.command.OustFromPartyRoom;
import app.l2nx.highfive.matching.command.StopSeekingParty;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.HashSet;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

public final class MatchingDecoders {
    /** The largest room the window of the client offers. */
    private static final int MAX_MEMBERS = 12;

    private static final int MAX_TITLE = 64;

    private MatchingDecoders() {}

    public static Object listRooms(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPartyMatchConfig", frame, in -> new ListPartyRooms(in.readIntLE(), search(in)));
    }

    public static Object manage(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPartyMatchList", frame, in -> {
            final int room = in.readIntLE();
            final RoomSettings settings = RoomSettings.builder()
                    .maxMembers(Math.clamp(in.readIntLE(), 2, MAX_MEMBERS))
                    .minLevel(in.readIntLE())
                    .maxLevel(in.readIntLE())
                    .lootType(in.readIntLE())
                    .title(StringUtils.truncate(Wire.readString(in), MAX_TITLE))
                    .build();
            return room > 0 ? new ChangePartyRoom(room, settings) : new OpenPartyRoom(settings);
        });
    }

    /** A click on a room names it, the button that joins any does not. */
    public static Object enter(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPartyMatchDetail", frame, in -> {
            final int room = in.readIntLE();
            return room > 0 ? new EnterPartyRoom(room) : new EnterAnyPartyRoom(search(in));
        });
    }

    public static Object dismiss(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestDismissPartyRoom", frame, in -> new DismissPartyRoom(in.readIntLE()));
    }

    public static Object leave(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestWithdrawPartyRoom", frame, in -> new LeavePartyRoom(in.readIntLE()));
    }

    public static Object oust(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestOustFromPartyRoom", frame, in -> new OustFromPartyRoom(in.readIntLE()));
    }

    public static Object invite(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestAskJoinPartyRoom", frame, in -> new InviteToPartyRoom(Wire.readString(in)));
    }

    public static Object answer(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("AnswerJoinPartyRoom", frame, in -> new AnswerPartyRoomInvitation(in.readIntLE() == 1));
    }

    public static Object listSeekers(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestListPartyMatchingWaitingRoom",
                frame,
                in -> ListPartySeekers.builder()
                        .page(in.readIntLE())
                        .minLevel(in.readIntLE())
                        .maxLevel(in.readIntLE())
                        .classIds(classes(in))
                        .name(in.isReadable() ? StringUtils.trimToNull(Wire.readString(in)) : null)
                        .build());
    }

    public static Object stopSeeking(ByteBuf frame, GameConnection connection) {
        return StopSeekingParty.INSTANCE;
    }

    private static RoomSearch search(ByteBuf in) {
        return new RoomSearch(in.readIntLE(), in.readIntLE() != 0);
    }

    private static Set<Integer> classes(ByteBuf in) {
        final int count = Bodies.count(in.readIntLE(), in, Integer.BYTES);
        final Set<Integer> classes = new HashSet<>();
        for (int i = 0; i < count; i++) {
            classes.add(in.readIntLE());
        }
        return classes;
    }
}
