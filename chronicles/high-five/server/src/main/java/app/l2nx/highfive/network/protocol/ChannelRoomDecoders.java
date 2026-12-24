/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.matching.ChannelRooms;
import app.l2nx.highfive.matching.RoomSearch;
import app.l2nx.highfive.matching.RoomSettings;
import app.l2nx.highfive.matching.command.ChangeChannelRoom;
import app.l2nx.highfive.matching.command.DismissChannelRoom;
import app.l2nx.highfive.matching.command.EnterChannelRoom;
import app.l2nx.highfive.matching.command.LeaveChannelRoom;
import app.l2nx.highfive.matching.command.ListChannelLeaders;
import app.l2nx.highfive.matching.command.ListChannelRooms;
import app.l2nx.highfive.matching.command.OpenChannelRoom;
import app.l2nx.highfive.matching.command.OustFromChannelRoom;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import org.apache.commons.lang3.StringUtils;

/** The matching rooms of command channels: both clients ask in the same way. */
public final class ChannelRoomDecoders {
    private static final int MIN_MEMBERS = 20;
    private static final int MAX_TITLE = 64;

    private ChannelRoomDecoders() {}

    public static Object list(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestExListMpccWaiting",
                frame,
                in -> new ListChannelRooms(in.readIntLE(), new RoomSearch(in.readIntLE(), in.readIntLE() != 0)));
    }

    public static Object manage(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExManageMpccRoom", frame, in -> {
            final int room = in.readIntLE();
            final RoomSettings settings = RoomSettings.builder()
                    .maxMembers(Math.clamp(in.readIntLE(), MIN_MEMBERS, ChannelRooms.MAX_MEMBERS))
                    .minLevel(in.readIntLE())
                    .maxLevel(in.readIntLE())
                    .lootType(in.readIntLE())
                    .title(StringUtils.truncate(Wire.readString(in), MAX_TITLE))
                    .build();
            return room > 0 ? new ChangeChannelRoom(room, settings) : new OpenChannelRoom(settings);
        });
    }

    /** The region that follows is always 0. */
    public static Object enter(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExJoinMpccRoom", frame, in -> new EnterChannelRoom(in.readIntLE()));
    }

    public static Object oust(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExOustFromMpccRoom", frame, in -> new OustFromChannelRoom(in.readIntLE()));
    }

    public static Object dismiss(ByteBuf frame, GameConnection connection) {
        return DismissChannelRoom.INSTANCE;
    }

    public static Object leave(ByteBuf frame, GameConnection connection) {
        return LeaveChannelRoom.INSTANCE;
    }

    public static Object listLeaders(ByteBuf frame, GameConnection connection) {
        return ListChannelLeaders.INSTANCE;
    }
}
