/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TargetMeTest {
    private final Player victim = mock(Player.class);
    private final Skill skill = mock(Skill.class);

    @BeforeEach
    void setUp() {
        when(victim.isPlayable()).thenReturn(true);
        when(victim.asPlayable()).thenReturn(victim);
        when(victim.controller()).thenReturn(victim);
    }

    private static List<AbstractEffect> effects() {
        return List.of(
                new TargetMe(new StatSet(Map.of("name", "TargetMe")), new StatSet()),
                new TargetMeProbability(new StatSet(Map.of("name", "TargetMeProbability")), new StatSet()));
    }

    private static Stream<Arguments> provocations() {
        return effects().stream()
                .flatMap(effect -> Stream.of(Player.class, Decoy.class, Servitor.class, Monster.class)
                        .map(kind -> argumentSet(effect.getName() + " of a " + kind.getSimpleName(), effect, kind)));
    }

    private static Creature provoker(Class<? extends Creature> kind) {
        final Creature provoker = mock(kind);
        final Player controller = (provoker instanceof Player player) ? player : mock(Player.class);
        when(provoker.asPlayer()).thenReturn(kind == Monster.class ? null : controller);
        return provoker;
    }

    @ParameterizedTest
    @MethodSource("provocations")
    void onStart_shouldSelectWhoProvokes(AbstractEffect effect, Class<? extends Creature> kind) {
        final Creature provoker = provoker(kind);

        WorldLoopExtension.runInPass(() -> effect.onStart(provoker, victim, skill));

        verify(victim).setTarget(provoker);
    }

    @ParameterizedTest
    @MethodSource("effects")
    void onStart_shouldLeaveTheTarget_whenTheHarmMayNotReachTheVictim(AbstractEffect effect) {
        when(skill.isDebuff()).thenReturn(true);
        when(victim.isInsideZone(ZoneId.PEACE)).thenReturn(true);
        final Creature provoker = provoker(Decoy.class);

        WorldLoopExtension.runInPass(() -> effect.onStart(provoker, victim, skill));

        verify(victim, never()).setTarget(any());
    }
}
