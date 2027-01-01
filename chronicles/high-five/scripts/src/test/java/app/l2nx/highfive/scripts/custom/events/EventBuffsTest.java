/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.scripts.custom.events.EventEntryTest.OpenEvent;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PLAYERS_PER_ADDRESS")
class EventBuffsTest {
    private static final String EVENTS = "app.l2nx.highfive.scripts.custom.events.EventEntryTest#events";
    private static final List<Integer> OF_A_FIGHTER = List.of(4_322, 4_323, 5_637, 4_324, 4_325, 4_326, 5_632);
    private static final List<Integer> OF_A_MAGE = List.of(4_322, 4_323, 5_637, 4_328, 4_329, 4_330, 4_331);

    private final Npc manager = mock(Npc.class);
    private final Player player = mock(Player.class);
    private MockedStatic<SkillData> skillData;
    private MockedStatic<Health> health;

    @BeforeEach
    void setUp() {
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenAnswer(call -> {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(call.getArgument(0));
            return skill;
        });
        skillData = mockStatic(SkillData.class);
        skillData.when(SkillData::getInstance).thenReturn(skills);
        health = mockStatic(Health.class);
    }

    @AfterEach
    void closeStatics() {
        health.close();
        skillData.close();
    }

    @ParameterizedTest
    @MethodSource(EVENTS)
    void buffHeal_shouldServeAFighterOfTheEvent(Class<? extends Event> type) {
        entersTheEvent();

        assertThat(askTheManagerOf(type)).isNull();

        verifyServedWith(OF_A_FIGHTER);
    }

    @ParameterizedTest
    @MethodSource(EVENTS)
    void buffHeal_shouldServeAMageOfTheEvent(Class<? extends Event> type) {
        entersTheEvent();
        when(player.isMageClass()).thenReturn(true);

        assertThat(askTheManagerOf(type)).isNull();

        verifyServedWith(OF_A_MAGE);
    }

    @ParameterizedTest
    @MethodSource(EVENTS)
    void buffHeal_shouldServeAGameMaster_outsideTheEvent(Class<? extends Event> type) {
        when(player.isGM()).thenReturn(true);

        assertThat(askTheManagerOf(type)).isNull();

        verifyServedWith(OF_A_FIGHTER);
    }

    @ParameterizedTest
    @MethodSource(EVENTS)
    void buffHeal_shouldOnlyShowThePage_inCombat(Class<? extends Event> type) {
        entersTheEvent();
        when(player.isInCombat()).thenReturn(true);

        assertThat(askTheManagerOf(type)).isEqualTo("manager-combat.html");

        verifyNotServed();
    }

    @ParameterizedTest
    @MethodSource(EVENTS)
    void buffHeal_shouldGiveNothing_outsideTheEvent(Class<? extends Event> type) {
        assertThat(askTheManagerOf(type)).isNull();

        verifyNotServed();
    }

    private void entersTheEvent() {
        WorldLoopExtension.runInPass(() -> EventPlayers.enter(player));
    }

    private String askTheManagerOf(Class<? extends Event> type) {
        try (OpenEvent open = new OpenEvent(type)) {
            return open.receive("BuffHeal", manager, player);
        }
    }

    private void verifyServedWith(List<Integer> expected) {
        final ArgumentCaptor<Skill> cast = ArgumentCaptor.forClass(Skill.class);
        verify(manager, times(expected.size())).doCast(cast.capture());
        verify(manager, times(expected.size())).setTarget(player);
        assertThat(cast.getAllValues()).extracting(Skill::getId).isEqualTo(expected);
        health.verify(() -> Health.fill(player));
    }

    private void verifyNotServed() {
        verify(manager, never()).doCast(any(Skill.class));
        health.verify(() -> Health.fill(any()), never());
    }
}
