/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class WorldNpcTest {
    private static final int GUARD = 90_031;
    private static final int MERCHANT = 90_032;

    private final List<Npc> all = new ArrayList<>();
    private final Npc first = npc(268_510_001, GUARD);
    private final Npc second = npc(268_510_002, GUARD);
    private final Npc merchant = npc(268_510_003, MERCHANT);

    private Npc npc(int handle, int id) {
        final Npc npc = mock(Npc.class);
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getId()).thenReturn(id);
        when(npc.isNpc()).thenReturn(true);
        when(npc.asNpc()).thenReturn(npc);
        all.add(npc);
        return npc;
    }

    @AfterEach
    void leaveTheWorld() {
        WorldLoopExtension.runInPass(() -> all.forEach(World::removeObject));
    }

    private static Npc guard() {
        return WorldLoopExtension.callInPass(() -> World.getNpc(GUARD));
    }

    private static void enter(Npc... npcs) {
        WorldLoopExtension.runInPass(() -> List.of(npcs).forEach(World::addObject));
    }

    private static void leave(Npc npc) {
        WorldLoopExtension.runInPass(() -> World.removeObject(npc));
    }

    @Test
    void getNpc_shouldFindIt_onlyWhileItIsInTheWorld() {
        assertThat(guard()).isNull();

        enter(merchant, first);
        assertThat(guard()).isSameAs(first);

        leave(first);
        assertThat(guard()).isNull();
    }

    /** A respawn is the same object that has left and comes again. */
    @Test
    void getNpc_shouldGiveTheOneThatHasComeFirst_andAfterItsRespawnTheOther() {
        enter(first, second);
        assertThat(guard()).isSameAs(first);

        leave(first);
        enter(first);
        assertThat(guard()).isSameAs(second);

        leave(second);
        assertThat(guard()).isSameAs(first);
    }

    @Test
    void getNpc_shouldFindOneInAnInstance() {
        when(first.getInstanceId()).thenReturn(300_001);

        enter(first);

        assertThat(guard()).isSameAs(first);
    }

    @Test
    void getNpc_shouldKeepTheOneInTheWorld_whenAnotherOfItsHandleComesAndGoes() {
        final Npc impostor = npc(first.getObjectId(), GUARD);
        enter(first, impostor);

        leave(impostor);

        assertThat(guard()).isSameAs(first);
    }

    @Test
    void getNpc_shouldFindItNoMore_whenItIsDisposedOfOutsideTheWorld() {
        enter(first);

        WorldLoopExtension.runInPass(() -> World.disposeOutOfBoundsObject(first));

        assertThat(guard()).isNull();
    }

    @Test
    void npcCounts_shouldCountEachTemplate() {
        enter(first, second, merchant);

        assertThat(WorldLoopExtension.callInPass(World::npcCounts))
                .containsEntry(GUARD, 2)
                .containsEntry(MERCHANT, 1);
    }
}
