/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.bot.observation.ObjectGone;
import app.l2nx.load.bot.observation.Observation;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Does to a pet or a player what the bots cannot. */
final class GameMaster extends GameClient {
    static final String NAME = "crashgm";
    static final int ACCESS_LEVEL = 100;

    private static final int COMMAND = 0x74;
    private static final int STATIC_OBJECT = 0x9F;
    private static final int NPC_INFO = 0x0C;
    private static final int NPC_TEMPLATE_BASE = 1_000_000;

    private final Set<Integer> gone = ConcurrentHashMap.newKeySet();
    /** Object id by the id of the gate. */
    private final Map<Integer, Integer> gates = new ConcurrentHashMap<>();
    /** Object id by the template; the last one seen of a kind. */
    private final Map<Integer, Integer> npcs = new ConcurrentHashMap<>();

    GameMaster(EventLoop loop) {
        this(loop, NAME);
    }

    GameMaster(EventLoop loop, String name) {
        super(loop, name, name, null, 0);
    }

    void kill(int objectId) {
        command("kill", objectId);
    }

    void resurrect(int objectId) {
        command("res", objectId);
    }

    void heal(int objectId) {
        command("heal", objectId);
    }

    void setKarma(int characterObjectId, int karma) {
        command("setkarma " + karma, characterObjectId);
    }

    /** Beside itself; it does not come again. */
    void spawnOnce(int npc) {
        command("spawn_once " + npc, objectId());
    }

    /** Of the weapon the character has in its hand. */
    void enchantWeapon(int characterObjectId, int level) {
        command("setew " + level, characterObjectId);
    }

    void givePremium(String character) {
        command("premium_add1 " + character, objectId());
    }

    void giveCurse(int characterObjectId) {
        command("cw_add " + CurseLaws.WEAPON, characterObjectId);
    }

    void endCurse() {
        command("cw_remove " + CurseLaws.WEAPON, objectId());
    }

    /** Whether a gate is near enough to be felled. */
    boolean sees(int gate) {
        return gates.containsKey(gate);
    }

    void fell(int gate) {
        kill(gates.get(gate));
    }

    boolean seesNpc(int npc) {
        return npcs.containsKey(npc);
    }

    void killNpc(int npc) {
        kill(npcs.get(npc));
    }

    /** To where this client stands. */
    void recall(String character) {
        command("recall " + character, objectId());
    }

    /** To the clan of the character. */
    void giveCastle(String castle, int characterObjectId) {
        command("setcastle " + castle, characterObjectId);
    }

    void beginFortSiege(int fort) {
        command("startfortsiege " + fort, objectId());
    }

    /** To the clan of the character: in a siege that is its victory. */
    void giveFort(int fort, int characterObjectId) {
        command("setfort " + fort, characterObjectId);
    }

    void sendOutOfTheHallSiege(int hall, String clan) {
        command("chsiege_removeAttacker " + hall + " " + clan, objectId());
    }

    /** Whether the object has left the world this client sees. */
    boolean isGone(int objectId) {
        return gone.contains(objectId);
    }

    private void command(String command, int targetObjectId) {
        click(targetObjectId);
        write(out -> {
            out.writeByte(COMMAND);
            Wire.writeString(out, command);
        });
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        if (opcode == STATIC_OBJECT) {
            gates.put(body.getIntLE(body.readerIndex()), body.getIntLE(body.readerIndex() + Integer.BYTES));
        } else if (opcode == NPC_INFO) {
            npcs.put(
                    body.getIntLE(body.readerIndex() + Integer.BYTES) - NPC_TEMPLATE_BASE,
                    body.getIntLE(body.readerIndex()));
        }
        super.received(opcode, body);
    }

    @Override
    public void observed(Observation observation) {
        super.observed(observation);
        if (observation instanceof ObjectGone left) {
            gone.add(left.objectId());
        }
    }
}
