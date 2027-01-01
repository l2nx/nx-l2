/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.SeedOfDestruction;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.spawn.Spawns;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminGraciaSeedsTest {
    private static final int EDRIC = 32_527;

    // Both seeds have been at the first stage; at the fourth none of them is open.
    @ParameterizedTest(name = "stage {0}: at {1}")
    @CsvSource({"4, 4", "0, 1", "-1, 1", "two, 1", "'', 1"})
    void onCommand_shouldSetAStageThatCanBeStored_andNoOther(String stage, int expected) {
        GraciaSeedsFixture.startAnew();
        final AdminGraciaSeeds commands = new AdminGraciaSeeds();
        final Player master = mock(Player.class);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<HtmCache> pages = mockStatic(HtmCache.class)) {
                pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class, RETURNS_DEEP_STUBS));

                commands.onCommand("admin_set_sodstate " + stage, master);
                commands.onCommand("admin_set_soistage " + stage, master);

                assertThat(new SeedOfDestruction(new Spawns()).stage()).isEqualTo(expected);
                assertThat(new SeedOfInfinity().stage()).isEqualTo(expected);
            }
        });
    }

    @Test
    void setSodstate_shouldOpenTheSeedOfDestruction_withItsDoors() {
        GraciaSeedsFixture.startAnew();

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
                    MockedStatic<World> world = mockStatic(World.class);
                    MockedStatic<Doors> doors = mockStatic(Doors.class)) {
                pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class, RETURNS_DEEP_STUBS));
                world.when(() -> World.getNpc(EDRIC)).thenReturn(mock(Npc.class));

                new AdminGraciaSeeds().onCommand("admin_set_sodstate 2", mock(Player.class));

                assertThat(new SeedOfDestruction(new Spawns()).isOpen()).isTrue();
                doors.verify(() -> Doors.open(any()), times(29));
            }
        });
    }
}
