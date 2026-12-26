/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureAttacked;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSummonSpawn;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSummonTalk;
import java.util.function.Consumer;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class SummonHooks {
    private final ScriptRegistration on;
    private final int[] npcIds;

    /** In the pass after it has come, also each time it comes back with its owner from a teleport. */
    public SummonHooks appears(Consumer<Summon> handler) {
        return listen(
                "appearance of a summon",
                EventType.ON_PLAYER_SUMMON_SPAWN,
                (OnPlayerSummonSpawn spawn) -> handler.accept(spawn.summon()));
    }

    /** Its owner opens its window by a click. */
    public SummonHooks clicked(Consumer<Summon> handler) {
        return listen(
                "click on a summon",
                EventType.ON_PLAYER_SUMMON_TALK,
                (OnPlayerSummonTalk click) -> handler.accept(click.summon()));
    }

    /** With each attempt of a weapon attack, also one that reach, sight or the rules of combat then stop. */
    public SummonHooks struckAt(Consumer<Summon> handler) {
        return listen(
                "swing at a summon",
                EventType.ON_CREATURE_ATTACKED,
                (OnCreatureAttacked swing) -> handler.accept((Summon) swing.target()));
    }

    /** The summon does not count as dead yet. */
    public SummonHooks died(Consumer<SummonDeath> handler) {
        return listen(
                "death of a summon",
                EventType.ON_CREATURE_DEATH,
                (OnCreatureDeath death) -> handler.accept(SummonDeath.builder()
                        .summon((Summon) death.target())
                        .killer(death.attacker())
                        .build()));
    }

    private <E extends IBaseEvent> SummonHooks listen(String hook, EventType type, Consumer<E> handler) {
        for (int npcId : npcIds) {
            on.listen(npcId, type, hook, handler);
        }
        return this;
    }
}
