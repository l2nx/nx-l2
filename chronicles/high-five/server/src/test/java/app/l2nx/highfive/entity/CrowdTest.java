/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.mount.Riders;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.shape.Shapes;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrowdTest {
    private final Viewers viewers = new Viewers();
    private final Player shown = mock(Player.class);
    private final ChangedState waiting = new ChangedState();
    private final Player near = viewer(0);
    private final Player far = viewer(1);

    @BeforeEach
    void twoViewersBecomeACrowd() {
        inPass(() -> {
            viewers.add(near, null);
            viewers.add(far, null);
            when(shown.changedState(ReplicationLane.VIEWERS)).thenReturn(waiting);
            viewers.becomeCrowd(shown);
        });
    }

    @Test
    void catchUp_shouldFindNobodyBehind_whenTheCrowdHasJustFormed() {
        inPass(() -> {
            assertThat(viewers.crowd().catchUp(near)).isFalse();
            assertThat(viewers.crowd().catchUp(far)).isFalse();
        });
    }

    @Test
    void catchUp_shouldFindAFarViewerBehindOnce_whenTheAppearanceHasChanged() {
        inPass(() -> {
            viewers.crowd().choose(chosen(near));
            viewers.crowd().appearanceSentToWhole();

            assertThat(viewers.crowd().catchUp(near)).isFalse();
            assertThat(viewers.crowd().catchUp(far)).isTrue();
            assertThat(viewers.crowd().catchUp(far)).isFalse();
        });
    }

    /** Everybody is sent it, so nobody is behind any more. */
    @Test
    void changeShape_shouldLeaveNobodyBehind() {
        inPass(() -> {
            viewers.crowd().choose(chosen(near));
            viewers.crowd().appearanceSentToWhole();
            turn(shown, 5);

            viewers.crowd().changeShape(shown);

            assertThat(viewers.crowd().catchUp(far)).isFalse();
        });
    }

    /** The send that waits is the one that brings the new shape, so it has to reach everybody. */
    @Test
    void changeShape_shouldBeTrueForTheFirstAppearance_whenOneWaitedAsTheCrowdFormed() {
        inPass(() -> {
            assertThat(viewers.crowd().changeShape(shown)).isFalse();

            waiting.add(StateChange.APPEARANCE, 0);
            viewers.becomeCrowd(shown);

            assertThat(viewers.crowd().changeShape(shown)).isTrue();
        });
    }

    /** The port of a group is made for a broadcast: a new one each time would be garbage by the megabyte. */
    @Test
    void choose_shouldKeepTheGroups_whenTheSameAreChosenAgain() {
        inPass(() -> {
            viewers.crowd().choose(chosen(near, far));
            final List<ClientPort> before = wholePorts();

            viewers.crowd().choose(chosen(far, near));

            assertThat(wholePorts()).containsExactlyElementsOf(before);
        });
    }

    @Test
    void choose_shouldSayHowManyBeginOrCeaseToSeeThePlayerWhole() {
        inPass(() -> {
            final Player third = viewer(2);
            viewers.add(third, null);

            assertThat(viewers.crowd().choose(chosen(near, far)))
                    .as("everybody saw it whole")
                    .isEqualTo(1);
            assertThat(viewers.crowd().choose(chosen(far, near))).isZero();
            assertThat(viewers.crowd().choose(chosen(near, third))).isEqualTo(2);
            assertThat(wholePorts()).containsExactlyInAnyOrder(near.getPort(), third.getPort());
        });
    }

    @Test
    void changeShape_shouldBeTrueForATransformationAndAMount_notForTheSameShapeAgain() {
        inPass(() -> {
            assertThat(viewers.crowd().changeShape(shown)).isFalse();

            turn(shown, 5);
            assertThat(viewers.crowd().changeShape(shown)).as("transformed").isTrue();

            Riders.onAStrider(shown, 12_526, 0);
            assertThat(viewers.crowd().changeShape(shown)).as("mounted").isTrue();
        });
    }

    @Test
    void forEachWholePort_shouldReachEverybody_beforeTheFirstChoice() {
        inPass(() -> assertThat(wholePorts()).containsExactlyInAnyOrder(near.getPort(), far.getPort()));
    }

    @Test
    void forEachWholePort_shouldReachOnlyTheChosen() {
        inPass(() -> {
            viewers.crowd().choose(chosen(near));

            assertThat(wholePorts()).containsExactly(near.getPort());
        });
    }

    @Test
    void showWholeTo_shouldAddAFarViewerOnce_untilTheNextChoice() {
        inPass(() -> {
            viewers.crowd().choose(chosen(near));
            assertThat(viewers.crowd().isFar(far)).isTrue();

            viewers.crowd().appearanceSentToWhole();
            assertThat(viewers.crowd().showWholeTo(far)).as("missed a change").isTrue();
            assertThat(viewers.crowd().showWholeTo(far)).as("told already").isFalse();
            assertThat(viewers.crowd().isFar(far)).isFalse();
            assertThat(wholePorts()).containsExactlyInAnyOrder(near.getPort(), far.getPort());

            viewers.crowd().choose(chosen(near));
            assertThat(viewers.crowd().isFar(far)).isTrue();
        });
    }

    @Test
    void forEachVictimSince_shouldCountFromTheLastAttack_andForgetTheOlderOnes() {
        inPass(() -> {
            viewers.crowd().attacked(near, 100);
            viewers.crowd().attacked(far, 100);
            viewers.crowd().attacked(far, 200);

            assertThat(victimsSince(100)).containsExactlyInAnyOrder(near, far);
            assertThat(victimsSince(101)).containsExactly(far);
            assertThat(victimsSince(0)).containsExactly(far);
        });
    }

    @Test
    void remove_shouldForgetAVictim_soThatNoPlayerWhoLeftIsKept() {
        inPass(() -> {
            viewers.crowd().attacked(far, 100);

            viewers.remove(far, null);

            assertThat(victimsSince(0)).isEmpty();
        });
    }

    @Test
    void remove_shouldForgetAViewer_soThatTheNextOneWithItsNumberIsNotTakenForIt() {
        inPass(() -> {
            viewers.crowd().choose(chosen(near, far));

            viewers.remove(far, null);

            assertThat(viewers.crowd().isSeenBy(viewer(1))).isFalse();
            assertThat(wholePorts()).containsExactly(near.getPort());
        });
    }

    /** It is sent the player as it is now. */
    @Test
    void add_shouldCountANewcomerAsUpToDate() {
        inPass(() -> {
            viewers.crowd().appearanceSentToWhole();
            final Player newcomer = viewer(2);

            viewers.add(newcomer, null);

            assertThat(viewers.crowd().isSeenBy(newcomer)).isTrue();
            assertThat(viewers.crowd().catchUp(newcomer)).isFalse();
        });
    }

    private List<Player> victimsSince(long time) {
        final List<Player> victims = new ArrayList<>();
        viewers.crowd().forEachVictimSince(time, victims::add);
        return victims;
    }

    private List<ClientPort> wholePorts() {
        final List<ClientPort> ports = new ArrayList<>();
        viewers.crowd().forEachWholePort(ports::add);
        return ports;
    }

    /** Inside a pass. */
    private static ChosenViewers chosen(Player... viewers) {
        final ChosenViewers chosen = new ChosenViewers();
        List.of(viewers).forEach(chosen::add);
        return chosen;
    }

    private static void inPass(Runnable body) {
        WorldLoopExtension.runInPass(body::run);
    }

    private static Player viewer(int number) {
        final ClientView view = mock(ClientView.class);
        when(view.number()).thenReturn(number);
        final Player player = mock(Player.class);
        when(player.clientView()).thenReturn(view);
        final RecordingPort port = new RecordingPort();
        when(player.getPort()).thenReturn(port);
        when(view.address()).thenReturn(port);
        return player;
    }

    /** Inside a pass. */
    private static void turn(Player player, int displayId) {
        final Transform transform = mock(Transform.class);
        when(transform.getDisplayId()).thenReturn(displayId);
        Shapes.set(player, transform);
    }
}
