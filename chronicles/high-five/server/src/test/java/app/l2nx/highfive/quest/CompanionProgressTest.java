/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PARTY")
class CompanionProgressTest {
    private static final int GIVER = 1;
    private static final String NAME = "Favor";

    private final Quests quests = new Quests();
    private final ScriptPlay play = new ScriptPlay(new Favor(quests));
    private final Player helper = play.player();
    private final Player companion = play.player();
    private final Clan clan = mock(Clan.class);

    @BeforeEach
    void joinTheClan() {
        when(helper.getClan()).thenReturn(clan);
        when(companion.getClan()).thenReturn(clan);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void advance_shouldGoFromTheStepItNames_only() {
        play.startQuest(companion, NAME, 2);

        assertThat(advance(1, 3)).isFalse();
        assertThat(play.stepOf(companion, NAME)).isEqualTo(2);
        assertThat(advance(2, 3)).isTrue();
        assertThat(advance(2, 3)).isFalse();

        assertThat(play.stepOf(companion, NAME)).isEqualTo(3);
    }

    @Test
    void ofCompanion_shouldKnowAMemberOfTheParty() {
        play.startQuest(companion, NAME, 1);
        when(helper.getClan()).thenReturn(null);
        assertThat(isKnown(companion)).as("of no clan together").isFalse();
        final Party party = mock(Party.class);
        when(helper.getParty()).thenReturn(party);
        assertThat(isKnown(companion)).as("alone in a party").isFalse();

        when(companion.getParty()).thenReturn(party);

        assertThat(isKnown(companion)).isTrue();
    }

    @Test
    void ofCompanion_shouldNotKnowAStranger_norOneOutOfTheGame() {
        play.startQuest(companion, NAME, 1);
        assertThat(isKnown(companion)).isTrue();

        assertThat(isKnown(null)).isFalse();
        when(companion.getClan()).thenReturn(mock(Clan.class));
        assertThat(isKnown(companion)).as("of another clan").isFalse();
        when(companion.getClan()).thenReturn(clan);
        when(companion.isOnline()).thenReturn(false);
        assertThat(isKnown(companion)).as("out of the game").isFalse();
    }

    @Test
    void ofCompanion_shouldNotKnowThePlayer_norWhoIsNotOnTheQuest() {
        play.startQuest(helper, NAME, 1);

        assertThat(isKnown(helper)).isFalse();
        assertThat(isKnown(companion)).isFalse();
        play.finishQuest(companion, NAME);
        assertThat(isKnown(companion)).isFalse();
    }

    @Test
    void isNear_shouldAskForDistanceInstanceAndLife() {
        final Attackable npc = play.npc(GIVER);
        assertThat(isNear(companion, npc)).isTrue();

        assertThat(isNear(null, npc)).isFalse();
        when(companion.getX()).thenReturn(GameSettings.PARTY.get().range() + 1);
        assertThat(isNear(companion, npc)).as("far away").isFalse();
        when(companion.getX()).thenReturn(0);
        when(companion.getInstanceId()).thenReturn(5);
        assertThat(isNear(companion, npc)).as("in another instance").isFalse();
        when(companion.getInstanceId()).thenReturn(0);
        when(companion.isDead()).thenReturn(true);
        assertThat(isNear(companion, npc)).as("dead").isFalse();
    }

    private boolean advance(int from, int to) {
        return WorldLoopExtension.<Boolean>callInPass(
                () -> quests.ofCompanion(helper, companion, Favor.class).advance(from, to));
    }

    private boolean isKnown(Player other) {
        return WorldLoopExtension.<Boolean>callInPass(() -> quests.ofCompanion(helper, other, Favor.class) != null);
    }

    private boolean isNear(Player other, Attackable npc) {
        return WorldLoopExtension.<Boolean>callInPass(() -> quests.isNear(other, npc));
    }

    @RequiredArgsConstructor
    private static final class Favor implements Script {
        private final Quests quests;

        @Override
        public void register(ScriptRegistration on) {
            quests.define(on, 1).start(GIVER).offer("offer.htm").accept("start.htm");
        }
    }
}
