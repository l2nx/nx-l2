/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.LOOT")
@ResourceLock("GameSettings.ITEM")
class DropsTest {
    private static final int REFLECTION = 5;

    private final LootScene scene = new LootScene();
    private final Npc golem = mock(Npc.class);
    private final Drops drops = new Drops();

    @BeforeEach
    void setUp() {
        when(golem.getInstanceId()).thenReturn(REFLECTION);
        final InstanceManager reflections = mock(InstanceManager.class);
        when(reflections.getInstance(anyInt())).thenReturn(mock(Instance.class));
        scene.bind(InstanceManager.class, InstanceManager::getInstance, reflections);
    }

    @AfterEach
    void tearDown() {
        scene.close();
    }

    @Test
    void nearest_shouldBeTheNearestOfTheKind_inTheReflectionOfTheNpc() {
        WorldLoopExtension.runInPass(() -> {
            lay(scene.ring, 200, REFLECTION);
            final GroundItem nearest = lay(scene.ring, 100, REFLECTION);
            lay(scene.stone, 50, REFLECTION);
            lay(scene.ring, 10, REFLECTION + 1);

            assertThat(drops.nearest(golem, 300, scene.ring.getId())).isSameAs(nearest);
        });
    }

    @Test
    void nearest_shouldBeNull_whenTheOnlyOneLiesFartherAwayThanTheRadius() {
        WorldLoopExtension.runInPass(() -> {
            final GroundItem ring = lay(scene.ring, 300, REFLECTION);

            assertThat(drops.nearest(golem, 300, scene.ring.getId())).isSameAs(ring);
            assertThat(drops.nearest(golem, 299, scene.ring.getId())).isNull();
        });
    }

    @Test
    void takeAway_shouldLeaveTheItemNeitherOnTheGround_norInABag() {
        WorldLoopExtension.runInPass(() -> {
            final GroundItem ring = lay(scene.ring, 100, REFLECTION);

            drops.takeAway(ring);

            assertThat(ring.isSpawned()).isFalse();
            assertThat(LootScene.onTheGround()).isEmpty();
            assertThat(scene.player.getInventory().getItems()).isEmpty();
        });
    }

    private GroundItem lay(EtcItem kind, int x, int reflection) {
        when(scene.player.getInstanceId()).thenReturn(reflection);
        final Item item = new Item(scene.held.registry().handleOf(EntityIds.next()), kind);
        return GroundItem.lay(item, scene.player, x, 0, 0);
    }
}
