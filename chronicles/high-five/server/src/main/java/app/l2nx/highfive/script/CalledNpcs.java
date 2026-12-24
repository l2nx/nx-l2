/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import java.util.ArrayList;
import java.util.List;

/**
 * Those who have come to one NPC, each for the player who has called it. What a script notes on the player ends when they
 * leave the game, and the one they have called may still be there when they are back.
 */
public final class CalledNpcs {
    private final List<CalledNpc> called = new ArrayList<>();

    public void add(Npc npc, Player caller) {
        called.removeIf(other -> !other.isThere());
        final CalledNpc one = new CalledNpc();
        one.set(npc, caller);
        called.add(one);
    }

    public boolean isAnyThereFor(Player player) {
        return !thereFor(player).isEmpty();
    }

    /** See {@link CalledNpc#isThere}: one of them may be dead. */
    public List<Npc> thereFor(Player player) {
        return called.stream()
                .filter(one -> one.isThere() && one.isCalledBy(player))
                .map(CalledNpc::npc)
                .toList();
    }
}
