/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.EkimusMouth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.interfaces.IPositionable;
import app.l2nx.highfive.managers.SeedOfInfinityManager;
import app.l2nx.highfive.mechanics.events.holders.OnSeedOfInfinityStage;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EkimusMouthTest {
    private static final int OPEN = 32_537;
    private static final int CLOSED = 32_538;

    private final List<Integer> standing = new ArrayList<>();
    private MockedStatic<SeedOfInfinityManager> seed;
    private MockedStatic<Quest> spawning;
    private EkimusMouth script;

    @BeforeEach
    void setUp() {
        seed = mockStatic(SeedOfInfinityManager.class);
        spawning = mockStatic(Quest.class, CALLS_REAL_METHODS);
        spawning.when(() -> Quest.addSpawn(anyInt(), any(IPositionable.class))).thenAnswer(call -> {
            final Integer npcId = call.getArgument(0);
            final Npc npc = mock(Npc.class);
            doAnswer(_ -> standing.remove(npcId)).when(npc).deleteMe();
            standing.add(npcId);
            return npc;
        });
        // The constructor registers the script with the engine.
        script = mock(EkimusMouth.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(script, "mouths", new EkimusMouth.Mouths());
    }

    @AfterEach
    void closeStatics() {
        spawning.close();
        seed.close();
    }

    @ParameterizedTest(name = "stage {0}: {1}")
    @CsvSource({"1, 32537", "2, 32538", "3, 32538", "4, 32537", "5, 32538"})
    void mouths_shouldBeThoseOfTheStage_afterTheStartOfTheServer(int stage, int npcId) {
        seed.when(SeedOfInfinityManager::getCurrentStage).thenReturn(stage);

        WorldLoopExtension.runInPass(script::onActivate);

        assertThat(standing).hasSize(4).containsOnly(npcId);
    }

    @Test
    void mouths_shouldChangeWithTheStage() {
        seed.when(SeedOfInfinityManager::getCurrentStage).thenReturn(1);
        WorldLoopExtension.runInPass(script::onActivate);
        assertThat(standing).hasSize(4).containsOnly(OPEN);

        WorldLoopExtension.runInPass(() -> script.onStage(new OnSeedOfInfinityStage(2)));

        assertThat(standing).hasSize(4).containsOnly(CLOSED);
    }
}
