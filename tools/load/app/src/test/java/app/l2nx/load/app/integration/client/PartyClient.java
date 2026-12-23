/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.client;

import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.serverpackets.GameServerOpcode;
import app.l2nx.protocol.game.p557.wire.CAnswerJoinParty;
import app.l2nx.protocol.game.p557.wire.CBuilderCommand;
import app.l2nx.protocol.game.p557.wire.CJoinParty;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Keeps what the server says of matching rooms, the party and the command channel. */
public final class PartyClient extends P557Client {
    public static final int GUEST = 0;
    public static final int OWNER = 1;
    public static final int IN_PARTY_OF_OWNER = 2;

    private static final int EVERYWHERE = -1;
    private static final int EVERY_LEVEL = 1;
    private static final int LIST_ROOMS = 0x7F;
    private static final int MANAGE_ROOM = 0x80;
    private static final int ENTER_ROOM = 0x81;
    private static final int USER_COMMAND = 0xB3;
    private static final int LEAVE_CHANNEL = 96;
    private static final int EX_CLIENT = 0xD0;
    private static final int INVITE_TO_CHANNEL = 0x06;
    private static final int ANSWER_CHANNEL = 0x07;
    private static final int PARTY_INVITED = 0x39;
    private static final int PARTY_SHOWN = 0x4E;
    private static final int ROOMS = 0x9C;
    private static final int ROOM = 0x9D;
    private static final int EX_SERVER = 0xFE;
    private static final int ROOM_MEMBERS = 0x08;
    private static final int ROOM_MEMBER = 0x0A;
    private static final int LEFT = 2;
    private static final int CHANNEL_OPENED = 0x12;
    private static final int CHANNEL_CLOSED = 0x13;
    private static final int CHANNEL_INVITED = 0x1A;

    /** Id of each room of the last page, by the name of its owner. */
    private volatile Map<String, Integer> rooms = Map.of();
    /** Standing by name. */
    private final Map<String, Integer> roomMembers = new ConcurrentHashMap<>();

    private final List<String> invitations = new CopyOnWriteArrayList<>();
    private volatile int room;
    private volatile boolean inGame;
    private volatile boolean partyShown;
    private volatile boolean inChannel;

    public PartyClient(EventLoop loop, String name) {
        super(loop, name, true);
    }

    public boolean isInGame() {
        return inGame;
    }

    public Map<String, Integer> rooms() {
        return rooms;
    }

    /** @return id of the room shown last, 0 for none */
    public int room() {
        return room;
    }

    public Map<String, Integer> roomMembers() {
        return Collections.unmodifiableMap(roomMembers);
    }

    public boolean isPartyShown() {
        return partyShown;
    }

    public boolean isInChannel() {
        return inChannel;
    }

    /** @return who has invited this player, into a party or a channel, in order */
    public List<String> invitations() {
        return List.copyOf(invitations);
    }

    /** What a game master writes behind {@code //}. */
    public void command(String line) {
        write(new CBuilderCommand(line)::write);
    }

    public void openRoom(String title) {
        write(out -> Wire.writeString(
                out.writeByte(MANAGE_ROOM)
                        .writeIntLE(0)
                        .writeIntLE(9)
                        .writeIntLE(1)
                        .writeIntLE(85)
                        .writeIntLE(0),
                title));
    }

    public void listRooms() {
        write(out ->
                out.writeByte(LIST_ROOMS).writeIntLE(1).writeIntLE(EVERYWHERE).writeIntLE(EVERY_LEVEL));
    }

    public void enterRoom(int id) {
        write(out -> out.writeByte(ENTER_ROOM).writeIntLE(id).writeZero(4 * Integer.BYTES));
    }

    public void inviteToParty(String name) {
        write(new CJoinParty(name, 0)::write);
    }

    public void acceptParty() {
        write(new CAnswerJoinParty(1)::write);
    }

    public void inviteToChannel(String name) {
        write(out -> Wire.writeString(out.writeByte(EX_CLIENT).writeShortLE(INVITE_TO_CHANNEL), name));
    }

    public void acceptChannel() {
        write(out -> out.writeByte(EX_CLIENT)
                .writeShortLE(ANSWER_CHANNEL)
                .writeIntLE(1)
                .writeIntLE(0));
    }

    public void leaveChannel() {
        write(out -> out.writeByte(USER_COMMAND).writeIntLE(LEAVE_CHANNEL));
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        if (opcode == GameServerOpcode.USER_INFO.opcode()) {
            inGame = true;
        } else if (opcode == PARTY_INVITED) {
            invitations.add(Wire.readString(body));
        } else if (opcode == PARTY_SHOWN) {
            partyShown = true;
        } else if (opcode == ROOMS) {
            list(body);
        } else if (opcode == ROOM) {
            room = body.readIntLE();
        } else if (opcode == EX_SERVER) {
            receivedExtended(body.readUnsignedShortLE(), body);
        }
    }

    private void receivedExtended(int opcode, ByteBuf body) {
        switch (opcode) {
            case ROOM_MEMBERS -> {
                body.skipBytes(Integer.BYTES);
                roomMembers.clear();
                for (int left = body.readIntLE(); left > 0; left--) {
                    readMember(body, false);
                }
            }
            case ROOM_MEMBER -> readMember(body, body.readIntLE() == LEFT);
            case CHANNEL_OPENED -> inChannel = true;
            case CHANNEL_CLOSED -> inChannel = false;
            case CHANNEL_INVITED -> invitations.add(Wire.readString(body));
            default -> {}
        }
    }

    private void readMember(ByteBuf body, boolean left) {
        body.skipBytes(Integer.BYTES);
        final String name = Wire.readString(body);
        body.skipBytes(3 * Integer.BYTES);
        final int standing = body.readIntLE();
        body.skipBytes(body.readIntLE() * Integer.BYTES);
        if (left) {
            roomMembers.remove(name);
        } else {
            roomMembers.put(name, standing);
        }
    }

    private void list(ByteBuf body) {
        body.skipBytes(Integer.BYTES);
        final Map<String, Integer> listed = new HashMap<>();
        for (int left = body.readIntLE(); left > 0; left--) {
            final int id = body.readIntLE();
            Wire.readString(body);
            body.skipBytes(4 * Integer.BYTES);
            listed.put(Wire.readString(body), id);
            for (int members = body.readIntLE(); members > 0; members--) {
                body.skipBytes(Integer.BYTES);
                Wire.readString(body);
            }
        }
        rooms = Map.copyOf(listed);
    }
}
