/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;

/**
 * The one NPC a player has called and nobody else may call meanwhile. The NPC itself is asked whether it is there: a
 * flag beside it stays set for good once the player who would clear it has left the world.
 */
public final class CalledNpc {
    private Npc npc;
    private int callerId;

    public void set(Npc npc, Player caller) {
        this.npc = npc;
        callerId = caller.getObjectId();
    }

    /**
     * A dead one is until the scripts have answered its kill, seconds after the death: who asks in between would get a
     * second one for the same step. Then it is not, though its body may still lie there.
     */
    public boolean isThere() {
        return (npc != null) && !npc.isDecayed() && (!npc.isDead() || isKillUntold());
    }

    private boolean isKillUntold() {
        return (npc instanceof Attackable attackable) && attackable.isKillUntold();
    }

    Npc npc() {
        return npc;
    }

    /** Whether this player was the last to call, also when the NPC is dead by now. */
    public boolean isCalledBy(Player player) {
        return callerId == player.getObjectId();
    }
}
