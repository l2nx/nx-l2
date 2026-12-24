/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DoorTest {
    @Nested
    class BroadcastStatusUpdate {
        @Test
        void broadcastStatusUpdate_shouldWaitWithWhatEveryViewerSees() {
            final ChangedState viewers = new ChangedState();
            final Door door = mock(Door.class);
            when(door.changedState(ReplicationLane.VIEWERS)).thenReturn(viewers);
            doCallRealMethod().when(door).broadcastStatusUpdate();

            final boolean waiting = WorldLoopExtension.callInPass(() -> {
                door.broadcastStatusUpdate();
                return !viewers.isEmpty();
            });

            assertThat(waiting).isTrue();
        }
    }

    @Nested
    class Repair {
        private static final int WHOLE = 900;

        private final Door door = StandIns.withVitals(mock(Door.class));

        @BeforeEach
        void gate() {
            when(door.getMaxHp()).thenReturn(WHOLE);
            doCallRealMethod().when(door).repair();
        }

        @Test
        void repair_shouldGiveADamagedDoorAllOfItsHp() {
            final double hp = WorldLoopExtension.callInPass(() -> {
                door.vitals().setHp(100, WHOLE);
                door.repair();
                return door.vitals().hp();
            });

            assertThat(hp).isEqualTo(WHOLE);
        }

        @Test
        void repair_shouldPutABrokenDoorUpAgain_withAllOfItsHp() {
            doAnswer(call -> {
                        door.vitals().setDead(false);
                        door.vitals().setHp(call.<Integer>getArgument(0), WHOLE);
                        return null;
                    })
                    .when(door)
                    .rebuild(anyInt());

            final double hp = WorldLoopExtension.callInPass(() -> {
                door.vitals().setDead(true);
                door.repair();
                return door.vitals().hp();
            });

            assertThat(hp).isEqualTo(WHOLE);
        }
    }

    @Nested
    class Shown {
        private final Door door = mock(Door.class);
        private final Player gameMaster = mock(Player.class);
        private final Player player = mock(Player.class);
        private final RecordingPort toGameMaster = new RecordingPort();
        private final RecordingPort toPlayer = new RecordingPort();

        @BeforeEach
        void viewers() {
            when(gameMaster.isGM()).thenReturn(true);
            when(gameMaster.getPort()).thenReturn(toGameMaster);
            when(player.getPort()).thenReturn(toPlayer);
            when(door.isVisibleFor(any())).thenReturn(true);
            doCallRealMethod().when(door).showToViewers();
            doCallRealMethod().when(door).sendInfo(any());
            doAnswer(call -> {
                        List.of(gameMaster, player).forEach(call.<Consumer<Player>>getArgument(0));
                        return null;
                    })
                    .when(door)
                    .forEachViewer(any());
            doAnswer(call -> {
                        List.of(toGameMaster, toPlayer).forEach(call.<Consumer<ClientPort>>getArgument(0));
                        return null;
                    })
                    .when(door)
                    .forEachViewerPort(any());
        }

        @ParameterizedTest(name = "a target by its data {0}")
        @ValueSource(booleans = {true, false})
        void door_shouldBeATargetForGameMasters_andForAllByItsData_atFirstSightAndLater(boolean targetable) {
            when(door.isTargetable()).thenReturn(targetable);

            WorldLoopExtension.runInPass(() -> {
                door.sendInfo(gameMaster);
                door.sendInfo(player);
                door.showToViewers();
            });

            assertThat(targetable(toGameMaster)).containsExactly(true, true);
            assertThat(targetable(toPlayer)).containsExactly(targetable, targetable);
        }

        @Test
        void showToViewers_shouldSwitchTheEffectOfTheDoor_whenItHasOne() {
            when(door.isTargetable()).thenReturn(true);
            when(door.getEmitter()).thenReturn(17);

            WorldLoopExtension.runInPass(door::showToViewers);

            assertThat(toPlayer.events()).last().isEqualTo(new EmitterSwitched(17, true));
        }

        private static List<Boolean> targetable(RecordingPort port) {
            return port.events().stream()
                    .map(DoorShown.class::cast)
                    .map(DoorShown::targetable)
                    .toList();
        }
    }
}
