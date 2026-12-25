/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.skill.Skills;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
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

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.DEATH_PENALTY")
class DeathPenaltyTest {
    private final Player player = WorldTestObjects.player(1);
    private final Creature killer = mock(Creature.class);
    private final Map<Integer, Skill> skills = IntStream.rangeClosed(1, 15)
            .boxed()
            .collect(Collectors.toMap(Function.identity(), DeathPenaltyTest::skill));
    private final ChangedSetting<DeathPenaltySettings> chance =
            ChangedSetting.of(GameSettings.DEATH_PENALTY, "chance=100");

    @BeforeEach
    void setUp() {
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.calcStat(any(), eq(1.0))).thenReturn(1.0);
        when(killer.isMonster()).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        chance.close();
    }

    private static Skill skill(int level) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(5_076);
        when(skill.getLevel()).thenReturn(level);
        return skill;
    }

    private Skill knownPenalty() {
        return WorldLoopExtension.callInPass(() -> Skills.known(player, 5_076));
    }

    private int levelAfter(int level, Runnable work) {
        final SkillData data = mock(SkillData.class);
        when(data.getSkill(eq(5_076), anyInt())).thenAnswer(call -> skills.get(call.<Integer>getArgument(1)));
        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<SkillData> stored = mockStatic(SkillData.class)) {
                stored.when(SkillData::getInstance).thenReturn(data);
                DeathPenalty.load(player, level);
                work.run();
                return DeathPenalty.levelOf(player);
            }
        });
    }

    @ParameterizedTest(name = "level {0}, killed by a player {1}, karma {2}: level {3}")
    @CsvSource({"0, false, 0, 1", "3, false, 0, 4", "15, false, 0, 15", "3, true, 0, 3", "3, true, 100, 4"})
    void risk_shouldRaiseThePenalty_forADeathByAMonsterOrWithKarma(
            int level, boolean byAPlayer, int karma, int expected) {
        when(killer.isMonster()).thenReturn(!byAPlayer);
        when(killer.isPlayable()).thenReturn(byAPlayer);
        WorldLoopExtension.runInPass(() -> Karma.set(player, karma));

        assertThat(levelAfter(level, () -> DeathPenalty.risk(player, killer))).isEqualTo(expected);
    }

    @Test
    void lighten_shouldPutTheSkillOfTheLevelBelowInThePlaceOfTheOther() {
        assertThat(levelAfter(3, () -> DeathPenalty.lighten(player))).isEqualTo(2);

        assertThat(knownPenalty()).isSameAs(skills.get(2));
    }

    @Test
    void lighten_shouldLeaveNoSkill_afterTheLastLevel() {
        assertThat(levelAfter(1, () -> DeathPenalty.lighten(player))).isZero();

        assertThat(knownPenalty()).isNull();
        verify(player).tell(MessageShown.of(MessageKey.YOUR_DEATH_PENALTY_HAS_BEEN_LIFTED));
    }
}
