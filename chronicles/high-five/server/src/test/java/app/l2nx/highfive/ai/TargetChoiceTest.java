/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.Monster;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TargetChoiceTest {
    @Nested
    class SoughtTargets {
        static Stream<Arguments> npcs() {
            final Attackable aggressive = mock(Monster.class);
            when(aggressive.isAggressive()).thenReturn(true);
            final Attackable chaos = mock(Monster.class);
            when(chaos.isChaos()).thenReturn(true);
            final Attackable fakePlayer = mock(Monster.class);
            when(fakePlayer.isFakePlayer()).thenReturn(true);
            return Stream.of(
                    Arguments.argumentSet("passive monster", mock(Monster.class), List.of()),
                    Arguments.argumentSet("aggressive monster", aggressive, List.of(Playable.class, Decoy.class)),
                    Arguments.argumentSet("guard", mock(Guard.class), List.of(Creature.class)),
                    Arguments.argumentSet("chaos monster", chaos, List.of(Creature.class)),
                    Arguments.argumentSet("fake player", fakePlayer, List.of(Creature.class)));
        }

        @ParameterizedTest
        @MethodSource("npcs")
        void soughtTargets_shouldBeWhatTheNpcAttacksOnSight(Attackable npc, List<Class<? extends Creature>> expected) {
            assertThat(TargetChoice.soughtTargets(npc)).isEqualTo(expected);
        }
    }
}
