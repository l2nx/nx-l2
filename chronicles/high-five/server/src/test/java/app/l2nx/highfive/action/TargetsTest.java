/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.OwnTargetSelected;
import app.l2nx.highfive.action.view.TargetCleared;
import app.l2nx.highfive.action.view.TargetSelected;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.movement.view.RunningChanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.world.combat.Hostility;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TargetsTest {
    private static final Duration INTERVAL = WorldLoopExtension.MOVEMENT_INTERVAL;
    private static final int PLAYER = 5;
    private static final int TARGET = 7;

    private final List<ViewEvent> own = new ArrayList<>();
    private final List<ViewEvent> seen = new ArrayList<>();
    private final Player player = mock(Player.class);
    private WorldObject selected;

    @BeforeEach
    void setUp() {
        final ClientPort ownPort = collecting(own);
        final ClientPort viewerPort = collecting(seen);
        when(player.getObjectId()).thenReturn(PLAYER);
        when(player.getLevel()).thenReturn(20);
        when(player.getPort()).thenReturn(ownPort);
        when(player.controller()).thenReturn(player);
        doAnswer(_ -> selected).when(player).getTarget();
        final Map<ReplicationLane, ChangedState> waiting = new EnumMap<>(ReplicationLane.class);
        doAnswer(call -> waiting.computeIfAbsent(call.getArgument(0), _ -> new ChangedState()))
                .when(player)
                .changedState(any());
        doAnswer(call -> {
                    call.<Consumer<ClientPort>>getArgument(0).accept(viewerPort);
                    return null;
                })
                .when(player)
                .forEachViewerPort(any());
    }

    @Test
    void show_shouldShowTheTargetToThePlayer_andTellTheViewers() {
        final Creature target = target(Creature.class);

        show(target, true);

        assertThat(own)
                .containsExactly(OwnTargetSelected.builder()
                        .handle(TARGET)
                        .levelDifference(-9)
                        .hp(150)
                        .maxHp(300)
                        .build());
        assertThat(seen).singleElement().isInstanceOfSatisfying(TargetSelected.class, event -> {
            assertThat(event.handle()).isEqualTo(PLAYER);
            assertThat(event.targetHandle()).isEqualTo(TARGET);
        });
    }

    /** The client gets every answer; the viewers see where a quick series ends, the first and the last of it. */
    @Test
    void show_shouldTellTheViewersTheLastTarget_whenThePlayerSelectsFasterThanTheInterval() {
        for (int i = 0; i < 8; i++) {
            final Creature target = target(Creature.class);
            when(target.getObjectId()).thenReturn(100 + i);
            show(target, false);
            WorldLoopExtension.passAfter(Duration.ofMillis(10));
        }
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(own).hasSize(8);
        assertThat(seen)
                .extracting(event -> ((TargetSelected) event).targetHandle())
                .containsExactly(100, 107);
    }

    @Test
    void clear_shouldLeaveTheViewersWithoutATarget_whenASelectionStillWaits() {
        show(target(Creature.class), false);
        show(target(Creature.class), false);

        WorldLoopExtension.runInPass(() -> {
            Targets.clear(player);
            selected = null;
        });
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(own.getLast()).isInstanceOf(TargetCleared.class);
        assertThat(seen).hasSize(2).last().isInstanceOf(TargetCleared.class);
    }

    /** Or the viewers would see it strike the target before. */
    @Test
    void show_shouldReachTheViewersBeforeAHit() {
        show(target(Creature.class), false);
        final Creature next = target(Creature.class);
        when(next.getObjectId()).thenReturn(9);
        show(next, false);

        WorldLoopExtension.runInPass(() -> Replication.emit(player, new RunningChanged(PLAYER, true)));

        assertThat(seen).hasSize(3);
        assertThat(seen.get(1))
                .isInstanceOfSatisfying(
                        TargetSelected.class,
                        event -> assertThat(event.targetHandle()).isEqualTo(9));
        assertThat(seen.get(2)).isInstanceOf(RunningChanged.class);
    }

    /** In a fight between players it matters who aims at whom: only the others wait. */
    @Test
    void show_shouldTellThePlayerWhoIsSelectedAtOnce_whileTheOthersWait() {
        final List<ViewEvent> told = new ArrayList<>();
        final Player victim = victimWithThePlayerInView(told);
        show(target(Creature.class), false);

        show(victim, true);

        assertThat(told).singleElement().isInstanceOf(TargetSelected.class);
        assertThat(seen).as("the others wait").hasSize(1);
    }

    /** It would keep a target that it is never told to drop. */
    @Test
    void show_shouldTellAFarPlayerNothing_whenItIsSelected() {
        final List<ViewEvent> told = new ArrayList<>();
        final Player victim = victimWithThePlayerInView(told);
        final Crowd crowd = mock(Crowd.class);
        when(crowd.isFar(victim)).thenReturn(true);
        when(player.crowd()).thenReturn(crowd);

        show(victim, true);

        assertThat(told).isEmpty();
    }

    private Player victimWithThePlayerInView(List<ViewEvent> told) {
        final ClientPort port = collecting(told);
        final Player victim = target(Player.class);
        final ClientView view = mock(ClientView.class);
        when(view.contains(player)).thenReturn(true);
        when(victim.controller()).thenReturn(victim);
        when(victim.clientView()).thenReturn(view);
        when(victim.getPort()).thenReturn(port);
        when(player.clientView()).thenReturn(mock(ClientView.class));
        return victim;
    }

    @Test
    void show_shouldShowAFarPlayerWhole_whenItIsSelected() {
        final Player selected = target(Player.class);
        final Crowd crowd = mock(Crowd.class);
        when(selected.crowd()).thenReturn(crowd);

        show(selected, false);

        verify(crowd).showWholeTo(player);
    }

    /** 12,345 HP of 20,000; whoever is allowed to know them gets the numbers. */
    @ParameterizedTest(name = "party {0}, duel {1}, one match {2}, game master {3}: {4} of {5}")
    @CsvSource({
        "false, false, false, false, 62, 100",
        "true, false, false, false, 12345, 20000",
        "false, true, false, false, 12345, 20000",
        "false, false, true, false, 12345, 20000",
        "false, false, false, true, 12345, 20000"
    })
    void show_shouldTellAStrangerOnlyTheShareOfTheHp(
            boolean party, boolean duel, boolean match, boolean gm, int hp, int maxHp) {
        final Player other = playerWith(12_345);
        final Party members = mock(Party.class);
        when(members.containsPlayer(other)).thenReturn(party);
        when(player.isInParty()).thenReturn(true);
        when(player.getParty()).thenReturn(members);
        when(player.isInOlympiadMode()).thenReturn(true);
        when(other.isInOlympiadMode()).thenReturn(true);
        when(player.getOlympiadGameId()).thenReturn(3);
        when(other.getOlympiadGameId()).thenReturn(match ? 3 : 4);
        when(player.isGM()).thenReturn(gm);

        try (MockedStatic<Duels> duels = mockStatic(Duels.class)) {
            duels.when(() -> Duels.areInOneDuel(player, other)).thenReturn(duel);
            show(other, true);
        }

        assertHealth(hp, maxHp);
    }

    @ParameterizedTest(name = "{0} HP, dead {1}: {2}")
    @CsvSource({"0.5, false, 1", "1, false, 1", "19999, false, 100", "0, true, 0"})
    void show_shouldNotShowAStrangerDead_whoIsAlive(double hp, boolean dead, int share) {
        final Player other = playerWith(hp);
        when(other.isAlikeDead()).thenReturn(dead);

        show(other, true);

        assertHealth(share, 100);
    }

    private static Player playerWith(double hp) {
        final Player other = target(Player.class);
        when(other.getCurrentHp()).thenReturn(hp);
        when(other.getMaxHp()).thenReturn(20_000);
        return other;
    }

    private void assertHealth(int hp, int maxHp) {
        assertThat(own.getLast()).isInstanceOfSatisfying(OwnTargetSelected.class, event -> {
            assertThat(event.hp()).isEqualTo(hp);
            assertThat(event.maxHp()).isEqualTo(maxHp);
        });
    }

    @Test
    void show_shouldNotColourTheName_whenAClickDoesNotAttack() {
        show(target(Creature.class), false);

        assertThat(own.getLast())
                .isInstanceOfSatisfying(
                        OwnTargetSelected.class,
                        event -> assertThat(event.levelDifference()).isZero());
    }

    @Test
    void show_shouldSelectTheHelmOfAnAirship() {
        final Vehicle ship = mock(Vehicle.class);
        final Helm helm = mock(Helm.class);
        when(helm.handle()).thenReturn(9);
        when(ship.helm()).thenReturn(helm);

        WorldLoopExtension.runInPass(() -> Targets.show(player, ship));

        assertThat(own.getLast())
                .isInstanceOfSatisfying(
                        OwnTargetSelected.class,
                        event -> assertThat(event.handle()).isEqualTo(9));
    }

    @Test
    void show_shouldSelectAThingWithoutHp() {
        final StaticObject sign = mock(StaticObject.class);
        when(sign.getObjectId()).thenReturn(TARGET);

        WorldLoopExtension.runInPass(() -> {
            Targets.show(player, sign);
            selected = sign;
        });

        assertThat(own)
                .containsExactly(OwnTargetSelected.builder().handle(TARGET).build());
        assertThat(seen).singleElement().isInstanceOf(TargetSelected.class);
    }

    private void show(Creature target, boolean attacks) {
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<Hostility> hostility = mockStatic(Hostility.class)) {
                hostility.when(() -> Hostility.attacksOnClick(player, target)).thenReturn(attacks);
                Targets.show(player, target);
                selected = target;
            }
        });
    }

    private static <T extends Creature> T target(Class<T> type) {
        final T target = mock(type);
        when(target.getObjectId()).thenReturn(TARGET);
        when(target.getLevel()).thenReturn(29);
        when(target.getCurrentHp()).thenReturn(150.7);
        when(target.getMaxHp()).thenReturn(300);
        return target;
    }

    private static ClientPort collecting(List<ViewEvent> events) {
        return new ClientPort() {
            @Override
            public void emit(ViewEvent event) {
                events.add(event);
            }

            @Override
            public void emitAndClose(ViewEvent event) {}

            @Override
            public void legacy(LegacyPacket packet) {}

            @Override
            public void legacyAndClose(LegacyPacket packet) {}
        };
    }
}
