/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Hunts, alone or in a party it is asked into, and spoils. */
final class HunterClient extends TownClient {
    private static final int USE_SKILL = 0x39;
    private static final int INVITE = 0x42;
    private static final int ANSWER_INVITATION = 0x43;
    private static final int LEAVE_PARTY = 0x44;

    private static final int NPC_INFO = 0x0C;
    private static final int INVITED = 0x39;
    private static final int PARTY = 0x4E;
    private static final int MEMBER_JOINED = 0x4F;
    private static final int PARTY_CLOSED = 0x50;
    private static final int MEMBER_LEFT = 0x51;
    private static final int SYSTEM_MESSAGE = 0x62;
    private static final int SPOILED = 612;
    private static final String NO_DROP_IN_A_CAST = "cannot drop an item while casting";

    /**
     * The object ids of all monsters of the hunt it has ever seen: the server gives none a second time within minutes. Others
     * come as well, those of the shows of Fantasy Isle.
     */
    private final Set<Integer> monsters = ConcurrentHashMap.newKeySet();

    private volatile boolean inParty;
    private volatile boolean hasSpoiled;
    private volatile boolean isDropRefused;

    HunterClient(EventLoop loop, String name) {
        super(loop, name, null, 0);
    }

    /** @param distribution how the party shares what it finds */
    void invite(HunterClient other, int distribution) {
        write(out -> {
            out.writeByte(INVITE);
            Wire.writeString(out, other.account());
            out.writeIntLE(distribution);
        });
    }

    void leaveParty() {
        write(out -> out.writeByte(LEAVE_PARTY));
    }

    boolean isInParty() {
        return inParty;
    }

    /** On what it has selected. */
    void useSkill(int skill) {
        hasSpoiled = false;
        write(out -> out.writeByte(USE_SKILL).writeIntLE(skill).writeIntLE(0).writeByte(0));
    }

    /** Whether its last skill has made a monster sweepable. */
    boolean hasSpoiled() {
        return hasSpoiled;
    }

    @Override
    public void drop(int itemObjectId, long count) {
        isDropRefused = false;
        super.drop(itemObjectId, count);
    }

    /** Whether its last drop came in the middle of a cast. */
    boolean isDropRefused() {
        return isDropRefused;
    }

    Set<Integer> monsters() {
        return Set.copyOf(monsters);
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        switch (opcode) {
            case NPC_INFO -> {
                final int npcObjectId = own.readIntLE();
                if (own.readIntLE() - NPC_TEMPLATE_BASE == LootScenes.MONSTER) {
                    monsters.add(npcObjectId);
                }
            }
            case INVITED -> write(out -> out.writeByte(ANSWER_INVITATION).writeIntLE(1));
            case PARTY, MEMBER_JOINED -> inParty = true;
            // Of two there is none left when one goes.
            case PARTY_CLOSED, MEMBER_LEFT -> inParty = false;
            case SYSTEM_MESSAGE -> {
                if (own.readIntLE() == SPOILED) {
                    hasSpoiled = true;
                } else if (own.toString(StandardCharsets.UTF_16LE).contains(NO_DROP_IN_A_CAST)) {
                    isDropRefused = true;
                }
            }
            default -> {}
        }
    }
}
