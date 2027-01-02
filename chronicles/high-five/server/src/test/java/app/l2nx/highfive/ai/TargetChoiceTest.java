/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.teleport.ArrivalProtection;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class TargetChoiceTest {
    @Nested
    class SoughtTargets {
        static Stream<Arguments> npcs() {
            final Attackable aggressive = mock(Monster.class);
            when(aggressive.isAggressive()).thenReturn(true);
            final Attackable chaos = mock(Monster.class);
            when(chaos.isChaos()).thenReturn(true);
            return Stream.of(
                    Arguments.argumentSet("passive monster", mock(Monster.class), List.of()),
                    Arguments.argumentSet("aggressive monster", aggressive, List.of(Playable.class, Decoy.class)),
                    Arguments.argumentSet("guard", mock(Guard.class), List.of(Creature.class)),
                    Arguments.argumentSet("chaos monster", chaos, List.of(Creature.class)));
        }

        @ParameterizedTest
        @MethodSource("npcs")
        void soughtTargets_shouldBeWhatTheNpcAttacksOnSight(Attackable npc, List<Class<? extends Creature>> expected) {
            assertThat(TargetChoice.soughtTargets(npc)).isEqualTo(expected);
        }
    }

    @Nested
    @ExtendWith(WorldLoopExtension.class)
    @Execution(ExecutionMode.SAME_THREAD)
    @ResourceLock(WorldLoopExtension.LOCK)
    class LookAround {
        @ParameterizedTest(name = "has just entered: {0}")
        @ValueSource(booleans = {true, false})
        void lookAround_shouldNotNoticeWhoHasJustEntered(boolean justEntered) {
            final Player player = WorldTestObjects.player(7);
            final AccessLevel level = mock(AccessLevel.class);
            when(level.canTakeAggro()).thenReturn(true);
            when(player.getAccessLevel()).thenReturn(level);
            when(player.asPlayable()).thenReturn(player);
            final Monster monster = mock(Monster.class);
            when(monster.isAggressive()).thenReturn(true);
            when(monster.isLeavingAlone(any())).thenCallRealMethod();
            when(monster.isInsideRadius3D(eq(player), anyInt())).thenReturn(true);

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<World> world = mockStatic(World.class);
                        MockedStatic<Geo> geo = mockStatic(Geo.class);
                        MockedStatic<Hostility> hostility = mockStatic(Hostility.class)) {
                    world.when(() -> World.forEachVisibleObject(eq(monster), eq(Playable.class), any()))
                            .thenAnswer(call -> {
                                call.<Consumer<Playable>>getArgument(2).accept(player);
                                return null;
                            });
                    geo.when(() -> Geo.canSee(monster, player)).thenReturn(true);
                    hostility
                            .when(() -> Hostility.aggressiveTo(monster, player))
                            .thenReturn(true);
                    if (justEntered) {
                        ArrivalProtection.SPAWN.begin(player);
                    }

                    new TargetChoice(monster).lookAround();
                }
            });

            verify(monster, times(justEntered ? 0 : 1)).addDamageHate(player, 0, 0);
        }
    }
}
