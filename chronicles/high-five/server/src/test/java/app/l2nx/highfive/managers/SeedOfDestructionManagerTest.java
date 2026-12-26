/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.gracia.GraciaSeed;
import app.l2nx.highfive.gracia.GraciaSeeds;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.GraciaSettings;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
@ResourceLock("GameSettings.GRACIA")
class SeedOfDestructionManagerTest {
    private final ChangedSetting<GraciaSettings> settings =
            ChangedSetting.of(GameSettings.GRACIA, "destruction.tiat-kills=3");
    private final List<String> heard = new ArrayList<>();
    private MockedStatic<World> world;
    private MockedStatic<ScriptManager> scripts;

    @BeforeEach
    void stubWorld() {
        GraciaSeedsFixture.startAnew();
        world = mockStatic(World.class);
        world.when(() -> World.getNpc(anyInt())).thenReturn(mock(Npc.class));

        final Quest energySeeds = mock(Quest.class);
        doAnswer(call -> heard.add(call.getArgument(0) + " at the saved stage " + savedStage()))
                .when(energySeeds)
                .notifyEvent(any(), any(), any());
        final ScriptManager manager = mock(ScriptManager.class);
        when(manager.getScript(SeedOfDestructionManager.ENERGY_SEEDS)).thenReturn(energySeeds);
        scripts = mockStatic(ScriptManager.class);
        scripts.when(ScriptManager::getInstance).thenReturn(manager);
    }

    @AfterEach
    void releaseWorld() {
        scripts.close();
        world.close();
        settings.close();
    }

    private static int savedStage() {
        return GraciaSeeds.of(GraciaSeed.DESTRUCTION).stage();
    }

    @Nested
    class IncreaseSoDTiatKilled {
        @ParameterizedTest(name = "{0} kills: stage {1}, told {2} times")
        @CsvSource({"1, 1, 0", "2, 1, 0", "3, 2, 1", "4, 2, 1"})
        void increaseSoDTiatKilled_shouldTellTheScript_onlyWithTheKillThatOpensTheSeed(int kills, int stage, int told) {
            final int actual = WorldLoopExtension.callInPass(() -> {
                final SeedOfDestructionManager manager = new SeedOfDestructionManager();
                for (int i = 0; i < kills; i++) {
                    manager.increaseSoDTiatKilled();
                }
                return manager.getSoDState();
            });

            assertThat(actual).isEqualTo(stage);
            assertThat(heard).hasSize(told).allMatch("StartSoDAi at the saved stage 2"::equals);
        }
    }
}
