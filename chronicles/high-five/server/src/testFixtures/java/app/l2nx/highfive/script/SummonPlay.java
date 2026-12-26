/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureAttacked;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSummonSpawn;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSummonTalk;
import app.l2nx.highfive.mechanics.events.returns.AbstractEventReturn;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public final class SummonPlay {
    private final ScriptPlay play;

    /** Every call is another summon of this kind; the owner has the last one. */
    public Summon summon(Player owner, int npcId) {
        final Summon summon = mock(Summon.class);
        // No template stub: it leads back to the script, and nothing resets this mock (see ScriptPlay#close).
        when(summon.getId()).thenReturn(npcId);
        when(summon.getOwner()).thenReturn(owner);
        when(owner.getSummon()).thenReturn(summon);
        return summon;
    }

    public void appear(Summon summon) {
        fire(summon, new OnPlayerSummonSpawn(summon));
    }

    public void click(Summon summon) {
        fire(summon, new OnPlayerSummonTalk(summon));
    }

    /** @return whether the script refuses the swing of a weapon */
    public boolean swing(Creature attacker, Summon summon) {
        return fire(
                        summon,
                        OnCreatureAttacked.builder()
                                .attacker(attacker)
                                .target(summon)
                                .build())
                .stream()
                .anyMatch(answer -> answer instanceof TerminateReturn end && end.terminate());
    }

    public void die(Summon summon, Creature killer) {
        fire(summon, OnCreatureDeath.builder().attacker(killer).target(summon).build());
    }

    private List<AbstractEventReturn> fire(Summon summon, IBaseEvent event) {
        final List<AbstractEventReturn> answers = WorldLoopExtension.callInPass(
                () -> NpcData.getInstance().getTemplate(summon.getId()).getListeners(event.getType()).stream()
                        .map(listener -> listener.executeEvent(event, AbstractEventReturn.class))
                        .filter(Objects::nonNull)
                        .toList());
        // A handler that has failed turns the test red here.
        play.pass(Duration.ZERO);
        return answers;
    }
}
