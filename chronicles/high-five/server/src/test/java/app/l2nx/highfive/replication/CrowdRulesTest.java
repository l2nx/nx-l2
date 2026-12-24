/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.mechanics.stats.Stats;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.CrowdEvent.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** The rules of the capability game/client-view/crowd, one row for each kind. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrowdRulesTest {
    private final ClientPort all = new RecordingPort();
    private final ClientPort whole = new RecordingPort();
    private final Crowd crowd = mock(Crowd.class);
    private final Player player = mock(Player.class);

    @BeforeEach
    void ports() {
        doAnswer(call -> {
                    call.<Consumer<ClientPort>>getArgument(0).accept(all);
                    return null;
                })
                .when(player)
                .forEachViewerPort(any());
        doAnswer(call -> {
                    call.<Consumer<ClientPort>>getArgument(0).accept(whole);
                    return null;
                })
                .when(crowd)
                .forEachWholePort(any());
    }

    @ParameterizedTest
    @CsvSource({
        "HIT, false",
        "CAST, false",
        "ANIMATION, false",
        "TURN, false",
        "TARGET, false",
        "END, true",
        "APPEARANCE, false",
        "SHAPE, true",
        "MOVEMENT, true",
        "LIFE, true",
        "COMBAT_STANCE, true",
        "GESTURE, true",
        "OTHER, true"
    })
    void toViewers_shouldKeepAKindFromFarViewers_orNot(Kind kind, boolean everybody) {
        when(player.crowd()).thenReturn(crowd);

        assertThat(reached(kind)).containsExactly(everybody ? all : whole);
    }

    @ParameterizedTest
    @CsvSource({"CAST, true, false", "CAST, false, true", "OTHER, true, true"})
    void reaches_shouldFollowTheSameRule_forOneViewer(Kind kind, boolean far, boolean reached) {
        final Player viewer = mock(Player.class);
        when(player.crowd()).thenReturn(crowd);
        when(crowd.isFar(viewer)).thenReturn(far);

        assertThat(WorldLoopExtension.callInPass(() -> Replication.reaches(player, kind, viewer)))
                .isEqualTo(reached);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void toViewers_shouldReachEverybody_whenThereIsNoCrowd(Kind kind) {
        assertThat(reached(kind)).containsExactly(all);
    }

    @Test
    void toViewers_shouldRememberWhoMissedAnAppearance_butNotAMissedHit() {
        when(player.crowd()).thenReturn(crowd);

        reached(Kind.HIT);
        reached(Kind.APPEARANCE);

        verify(crowd, times(1)).appearanceSentToWhole();
    }

    @Test
    void showWhole_shouldSendTheAppearance_onlyWhenTheFarViewerMissedIt() {
        final Player viewer = mock(Player.class);
        when(player.crowd()).thenReturn(crowd);

        WorldLoopExtension.runInPass(() -> Replication.showWhole(player, viewer));
        verify(player, never()).sendInfo(viewer);

        when(player.getStats()).thenReturn(mock(Stats.class));
        when(crowd.showWholeTo(viewer)).thenReturn(true);
        WorldLoopExtension.runInPass(() -> Replication.showWhole(player, viewer));
        verify(player).sendInfo(viewer);
    }

    @Test
    void showWhole_shouldShowTheSummonToo() {
        final Player viewer = mock(Player.class);
        final Summon summon = mock(Summon.class);
        final Crowd ofTheSummon = mock(Crowd.class);
        when(player.hasSummon()).thenReturn(true);
        when(player.getSummon()).thenReturn(summon);
        when(summon.crowd()).thenReturn(ofTheSummon);

        WorldLoopExtension.runInPass(() -> Replication.showWhole(player, viewer));

        verify(ofTheSummon).showWholeTo(viewer);
    }

    @Test
    void attacked_shouldShowTheOwnerOfTheAttackerToTheOwnerOfTheTarget() {
        final Player victim = mock(Player.class);
        when(victim.clientView()).thenReturn(new ClientView(victim, 0));
        final Summon attacker = mock(Summon.class);
        final Summon target = mock(Summon.class);
        when(attacker.controller()).thenReturn(player);
        final Crowd ofTheAttacker = mock(Crowd.class);
        when(attacker.crowd()).thenReturn(ofTheAttacker);
        when(target.controller()).thenReturn(victim);
        when(player.crowd()).thenReturn(crowd);
        when(crowd.isFar(victim)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> Replication.attacked(attacker, target));

        verify(crowd).attacked(eq(victim), anyLong());
        verify(ofTheAttacker).attacked(eq(victim), anyLong());
        verify(crowd).showWholeTo(victim);
    }

    @Test
    void emit_shouldReachAFarTargetOnce_withItsSummon_andNobodyWhoSeesTheCasterWholeTwice() {
        final ClientPort farPort = mock(ClientPort.class);
        final Player far = mock(Player.class);
        when(far.controller()).thenReturn(far);
        when(far.getPort()).thenReturn(farPort);
        final Summon itsSummon = mock(Summon.class);
        when(itsSummon.controller()).thenReturn(far);
        final ClientPort nearPort = mock(ClientPort.class);
        final Player near = mock(Player.class);
        when(near.controller()).thenReturn(near);
        when(near.getPort()).thenReturn(nearPort);
        when(player.crowd()).thenReturn(crowd);
        when(player.getPort()).thenReturn(mock(ClientPort.class));
        when(crowd.isFar(far)).thenReturn(true);

        WorldLoopExtension.runInPass(
                () -> Replication.emit(player, new Shown(Kind.CAST), List.of(near, far, itsSummon)));

        verify(farPort).emitShared(any());
        verify(nearPort, never()).emitShared(any());
    }

    @ParameterizedTest
    @CsvSource({"CAST, 1", "ANIMATION, 1", "GESTURE, 0"})
    void emit_shouldReachAFarTarget_onlyWhenTheRuleKeepsTheKindFromIt(Kind kind, int times) {
        final ClientPort aimedAt = mock(ClientPort.class);
        final Player target = mock(Player.class);
        when(target.controller()).thenReturn(target);
        when(target.getPort()).thenReturn(aimedAt);
        when(player.crowd()).thenReturn(crowd);
        when(player.getPort()).thenReturn(mock(ClientPort.class));
        when(crowd.isFar(target)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> Replication.emit(player, new Shown(kind), List.of(target)));

        verify(aimedAt, times(times)).emitShared(any());
    }

    private record Shown(Kind crowdKind) implements ViewEvent, CrowdEvent {}

    private List<ClientPort> reached(Kind kind) {
        final List<ClientPort> ports = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> Replication.toViewers(player, kind, ports::add));
        return ports;
    }
}
