/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartySettings;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** Who of a party gets what a kill gives. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PARTY")
class QuestPartyTest {
    private static final int RANGE = 1_500;
    private static final int STEP = 2;
    private static final int DRAWS = 20_000;

    private final ChangedSetting<PartySettings> range = ChangedSetting.of(GameSettings.PARTY);
    private final Npc npc = mock(Npc.class, withSettings().stubOnly());
    private final Player killer = player(STEP);
    private final Player near = player(STEP);
    private final Player other = player(STEP);
    private Quest quest;

    @BeforeEach
    void kill() {
        range.to("range=" + RANGE);
        try (MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class)) {
            scripts.when(ScriptManager::getInstance)
                    .thenReturn(mock(ScriptManager.class, withSettings().stubOnly()));
            quest = WorldLoopExtension.callInPass(() -> new Quest(-1));
        }
    }

    @AfterEach
    void restoreTheRange() {
        range.close();
    }

    @ParameterizedTest(name = "at step {0}, {1} away, in instance {2}")
    @CsvSource({"2, 100, 0, true", "1, 100, 0, false", "2, 1501, 0, true", "2, 100, 7, true"})
    void draw_shouldChooseALonePlayer_whoIsAtTheStep_whereverTheyAre(int step, int away, int instance, boolean chosen) {
        final Player alone = player(step);
        when(alone.getX()).thenReturn(away);
        when(alone.getInstanceId()).thenReturn(instance);

        assertThat(draw(alone, STEP)).isEqualTo(chosen ? alone : null);
    }

    @Test
    void draw_shouldGiveTheKillerTheChanceOfThreeMembers() {
        party(killer, near, other);

        final List<Player> drawn = draws();

        assertThat(share(drawn, killer)).isCloseTo(3 / 5.0, within(0.02));
        assertThat(share(drawn, near)).isCloseTo(1 / 5.0, within(0.02));
        assertThat(share(drawn, other)).isCloseTo(1 / 5.0, within(0.02));
    }

    @ParameterizedTest(name = "{0} away, in instance {1}")
    @CsvSource({"1501, 0", "0, 7"})
    void draw_shouldGiveNobodyAnything_whenItFallsOnOneWhoIsNotThere(int away, int instance) {
        when(other.getX()).thenReturn(away);
        when(other.getInstanceId()).thenReturn(instance);
        party(killer, near, other);

        final List<Player> drawn = draws();

        assertThat(share(drawn, null)).isCloseTo(1 / 5.0, within(0.02));
        assertThat(drawn).doesNotContain(other);
    }

    @Test
    void draw_shouldLeaveOutWhoeverIsNotAtTheStep_alsoTheKiller() {
        final Player stranger = player(STEP + 1);
        party(stranger, near);

        assertThat(draw(stranger, STEP)).isEqualTo(near);
    }

    @Test
    void draw_shouldChooseNobody_whenNobodyIsAtTheStep() {
        party(killer, near);

        assertThat(draw(killer, STEP + 1)).isNull();
    }

    @Test
    void draw_shouldAskOnlyForTheStartedQuest_withoutAStep() {
        final Player finished = player(STEP);
        when(finished.getQuestState(any()).isStarted()).thenReturn(false);
        final Player elsewhere = player(STEP + 1);
        party(finished, elsewhere);

        assertThat(draw(finished, -1)).isEqualTo(elsewhere);
    }

    @Test
    void draw_shouldGiveTheKillerTheLotsTheScriptNames() {
        party(killer, near);

        final List<Player> drawn = WorldLoopExtension.callInPass(() -> {
            final List<Player> result = new ArrayList<>();
            for (int i = 0; i < DRAWS; i++) {
                result.add(quest.getRandomPartyMemberState(killer, STEP, 1, npc).getPlayer());
            }
            return result;
        });

        assertThat(share(drawn, killer)).isCloseTo(1 / 2.0, within(0.02));
    }

    @Test
    void draw_shouldMeasureFromTheMonster_notFromTheKillerOrTheirTarget() {
        when(killer.getX()).thenReturn(10_000);
        when(killer.getTarget()).thenReturn(killer);
        party(killer, near);

        assertThat(draws()).containsOnly(killer, near);
    }

    private Player draw(Player by, int condition) {
        return WorldLoopExtension.callInPass(() -> {
            final QuestState state = quest.getRandomPartyMemberState(by, condition, npc);
            return state == null ? null : state.getPlayer();
        });
    }

    private List<Player> draws() {
        return WorldLoopExtension.callInPass(() -> {
            final List<Player> result = new ArrayList<>();
            for (int i = 0; i < DRAWS; i++) {
                final QuestState state = quest.getRandomPartyMemberState(killer, STEP, npc);
                result.add(state == null ? null : state.getPlayer());
            }
            return result;
        });
    }

    private static double share(List<Player> drawn, Player player) {
        return drawn.stream().filter(one -> one == player).count() / (double) DRAWS;
    }

    private static Player player(int step) {
        final Player player = mock(Player.class, withSettings().stubOnly());
        final QuestState state = mock(QuestState.class, withSettings().stubOnly());
        when(state.isStarted()).thenReturn(true);
        when(state.isCond(step)).thenReturn(true);
        when(state.getPlayer()).thenReturn(player);
        when(player.getQuestState(any())).thenReturn(state);
        return player;
    }

    private static void party(Player... members) {
        final Party party = mock(Party.class, withSettings().stubOnly());
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
            when(member.isInParty()).thenReturn(true);
        }
    }
}
