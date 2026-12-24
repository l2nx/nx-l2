/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.Targets;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.view.RelationShown;
import app.l2nx.highfive.replication.view.RelationsShown;
import app.l2nx.highfive.world.combat.Hostility;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RelationUpdatesTest {
    private final RecordingPort port = new RecordingPort();
    private final Player viewer = player(1, port);
    private MockedStatic<Hostility> hostility;
    private int toldBefore;

    @BeforeEach
    void peace() {
        hostility = mockStatic(Hostility.class);
    }

    @AfterEach
    void tearDown() {
        hostility.close();
    }

    private static Player player(int handle, RecordingPort port) {
        final Player player = WorldTestObjects.player(handle);
        when(player.isSpawned()).thenReturn(true);
        when(player.isVisibleFor(any())).thenReturn(true);
        when(player.getPort()).thenReturn(port);
        doCallRealMethod().when(player).tell(any(ViewEvent.class));
        final ChangedState waiting = new ChangedState();
        when(player.changedState(ReplicationLane.RELATIONS)).thenReturn(waiting);
        final ChangedState selection = new ChangedState();
        when(player.changedState(ReplicationLane.MOVEMENT)).thenReturn(selection);
        final ChangedState looks = new ChangedState();
        when(player.changedState(ReplicationLane.VIEWERS)).thenReturn(looks);
        return player;
    }

    private List<Player> inView(int count) {
        final List<Player> others = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            final Player other = player(100 + i, new RecordingPort());
            WorldTestObjects.show(viewer, other);
            others.add(other);
        }
        return others;
    }

    private List<Integer> handlesTold() {
        return port.events().stream()
                .filter(RelationsShown.class::isInstance)
                .flatMap(event -> ((RelationsShown) event).relations().stream())
                .map(RelationShown::handle)
                .toList();
    }

    @Test
    void tellChanged_shouldTellOnlyWhatHasChanged() {
        WorldLoopExtension.runInPass(() -> {
            final List<Player> others = inView(3);
            others.forEach(other -> RelationUpdates.tellIfChanged(other, viewer));
            toldBefore = port.events().size();
            hostility
                    .when(() -> Hostility.attacksOnClick(viewer, others.get(1)))
                    .thenReturn(true);

            RelationUpdates.tellChanged(viewer);
            RelationUpdates.tellChanged(viewer);
        });

        assertThat(handlesTold()).containsExactly(101);
    }

    @Test
    void tellIfChanged_shouldWriteOneEvent_forAllWhoGetTheSameAnswer() {
        final List<RecordingPort> strangers = List.of(new RecordingPort(), new RecordingPort());
        final RecordingPort enemyPort = new RecordingPort();
        final Player enemy = player(10, enemyPort);
        final Player shown = player(20, new RecordingPort());
        hostility.when(() -> Hostility.attacksOnClick(enemy, shown)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> RelationUpdates.tellIfChanged(
                shown, List.of(player(11, strangers.getFirst()), enemy, player(12, strangers.getLast()))));

        assertThat(strangers.getFirst().events())
                .singleElement()
                .isSameAs(strangers.getLast().events().getFirst())
                .isNotSameAs(enemyPort.events().getFirst());
    }

    @Test
    void tellChanged_shouldSplitWhatIsTooMuchForOnePacket() {
        WorldLoopExtension.runInPass(() -> {
            inView(RelationUpdates.MOST_IN_A_PACKET + 1);

            RelationUpdates.tellChanged(viewer);
        });

        assertThat(port.events()).hasSize(2);
        assertThat(handlesTold()).hasSize(RelationUpdates.MOST_IN_A_PACKET + 1).doesNotHaveDuplicates();
    }

    @Test
    void changed_shouldAskForTheMembers_andForThoseWhoSeeOneOfThem() {
        final Player bystander = player(2, new RecordingPort());
        final Player faraway = player(3, new RecordingPort());
        WorldLoopExtension.runInPass(() -> {
            final Player member = inView(1).getFirst();
            change(member, List.of(viewer, bystander));

            assertThat(List.of(viewer, bystander, faraway, member))
                    .extracting(player ->
                            player.changedState(ReplicationLane.RELATIONS).isEmpty())
                    .containsExactly(false, false, true, false);
        });
    }

    @Test
    void changedFor_shouldAskOnlyForTheGivenPlayers() {
        final Player bystander = player(2, new RecordingPort());
        WorldLoopExtension.runInPass(() -> {
            RelationUpdates.changedFor(List.of(viewer));

            assertThat(List.of(viewer, bystander))
                    .extracting(player ->
                            player.changedState(ReplicationLane.RELATIONS).isEmpty())
                    .containsExactly(false, true);
        });
    }

    @Test
    void changed_shouldTellEverybodyOfItsTargetFirst() {
        WorldLoopExtension.runInPass(() -> {
            final List<Player> others = inView(2);
            others.forEach(other -> RelationUpdates.tellIfChanged(other, viewer));
            toldBefore = port.events().size();
            when(viewer.getTarget()).thenReturn(others.get(1));
            change(others.getFirst(), List.of(viewer));
            // The siege goes on changing things in the pass that has marked them.
            hostility.when(() -> Hostility.attacksOnClick(any(), any())).thenReturn(true);
        });
        WorldLoopExtension.passAfter(Duration.ZERO);

        assertThat(port.events().get(toldBefore))
                .isInstanceOfSatisfying(
                        RelationShown.class,
                        relation -> assertThat(relation.handle()).isEqualTo(101));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"PVP, true", "SIEGE, true", "PEACE, true", "NO_PVP, true", "WATER, false", "TOWN, false"})
    void crossed_shouldAskForBothDirections_whenAClickDependsOnTheZone(ZoneId zone, boolean expected) {
        WorldLoopExtension.runInPass(() -> {
            inView(1);

            RelationUpdates.crossed(viewer, zone);

            assertThat(marked(viewer)).isEqualTo(List.of(expected, expected));
        });
    }

    @Test
    void placeChanged_shouldAskForNothing_whenNobodyIsAround() {
        WorldLoopExtension.runInPass(() -> {
            RelationUpdates.placeChanged(viewer);

            assertThat(marked(viewer)).isEqualTo(List.of(false, false));
        });
    }

    @Test
    void placeChanged_shouldTellWhoHasSelectedThePlayer_inTheNextPass() {
        WorldLoopExtension.runInPass(() -> {
            final Player crossing = inView(1).getFirst();
            WorldTestObjects.show(crossing, viewer);
            RelationUpdates.tellIfChanged(crossing, viewer);
            toldBefore = port.events().size();
            final PlayerStatus status = mock(PlayerStatus.class);
            doAnswer(call -> {
                        call.<Consumer<Creature>>getArgument(0).accept(viewer);
                        return null;
                    })
                    .when(status)
                    .forEachStatusListener(any());
            when(crossing.getStatus()).thenReturn(status);

            RelationUpdates.placeChanged(crossing);
            hostility.when(() -> Hostility.attacksOnClick(viewer, crossing)).thenReturn(true);
        });
        WorldLoopExtension.passAfter(Duration.ZERO);

        assertThat(port.events().subList(toldBefore, port.events().size()))
                .singleElement()
                .isInstanceOfSatisfying(
                        RelationShown.class,
                        relation -> assertThat(relation.attackable()).isTrue());
    }

    private static List<Boolean> marked(Player player) {
        return List.of(
                !player.changedState(ReplicationLane.RELATIONS).isEmpty(),
                !player.changedState(ReplicationLane.VIEWERS).isEmpty());
    }

    private static void change(Player member, List<Player> viewers) {
        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.viewersOf(any())).thenReturn(viewers);

            RelationUpdates.changed(List.of(member));
        }
    }

    @Test
    void show_shouldTellTheRelationOfTheSelectedPlayerFirst_whenItsTurnHasNotComeYet() {
        WorldLoopExtension.runInPass(() -> {
            final Player enemy = inView(1).getFirst();
            RelationUpdates.tellIfChanged(enemy, viewer);
            toldBefore = port.events().size();
            hostility.when(() -> Hostility.attacksOnClick(viewer, enemy)).thenReturn(true);

            Targets.show(viewer, enemy);
        });

        assertThat(port.events().get(toldBefore))
                .isInstanceOfSatisfying(
                        RelationShown.class,
                        relation -> assertThat(relation.attackable()).isTrue());
    }
}
