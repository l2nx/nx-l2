/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.view.OwnSummonShown;
import app.l2nx.highfive.replication.view.RelationShown;
import app.l2nx.highfive.replication.view.SummonShown;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SummonInCrowdTest {
    private final Summon summon = mock(Summon.class);
    private final Crowd crowd = mock(Crowd.class);
    private final Player near = viewer();
    private final Player far = viewer();

    private static Player viewer() {
        final Player viewer = mock(Player.class);
        final RecordingPort port = new RecordingPort();
        when(viewer.getPort()).thenReturn(port);
        doCallRealMethod().when(viewer).tell(any(ViewEvent.class));
        WorldTestObjects.place(viewer);
        return viewer;
    }

    private static List<ViewEvent> toldTo(Player viewer) {
        return ((RecordingPort) viewer.getPort()).events();
    }

    private static void assertTold(Player viewer, Class<? extends ViewEvent> event) {
        assertThat(toldTo(viewer)).singleElement().isInstanceOf(event);
    }

    @BeforeEach
    void setUp() {
        when(summon.crowd()).thenReturn(crowd);
        when(crowd.isFar(far)).thenReturn(true);
        doAnswer(call -> {
                    List.of(near, far).forEach(call.<Consumer<Player>>getArgument(0));
                    return null;
                })
                .when(summon)
                .forEachViewer(any());
        doCallRealMethod().when(summon).showChanged();
        doCallRealMethod().when(summon).showTo(any());
        doCallRealMethod().when(summon).setOwner(any());
    }

    private static void run(Runnable step) {
        try (MockedStatic<Hostility> _ = mockStatic(Hostility.class)) {
            WorldLoopExtension.runInPass(step);
        }
    }

    @Test
    void showChanged_shouldKeepTheChangeFromFarViewers_andRememberThem() {
        run(summon::showChanged);

        assertTold(near, SummonShown.class);
        assertThat(toldTo(far)).isEmpty();
        verify(crowd).appearanceSentToWhole();
    }

    @Test
    void showTo_shouldGiveTheOwnerItsWindow_andTheOthersTheCreature() {
        run(() -> {
            summon.setOwner(near);
            summon.showTo(List.of(near, far));
        });

        assertTold(near, OwnSummonShown.class);
        assertTold(far, SummonShown.class);
    }

    /** The 557 client takes the relation of a summon from each look, and a look for all has none. */
    @Test
    void showChanged_shouldTellTheRelationAfterTheLook() {
        final Player owner = mock(Player.class);
        when(summon.getOwner()).thenReturn(owner);
        when(summon.controller()).thenReturn(owner);

        run(summon::showChanged);

        assertThat(toldTo(near))
                .extracting(ViewEvent::getClass)
                .containsExactly(SummonShown.class, RelationShown.class);
    }
}
