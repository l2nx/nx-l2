/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.AbyssGaze;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.SeedOfInfinityManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
class AbyssGazeTest {
    private static final Path PAGES = Path.of("data/scripts/ai/areas/Gracia/AI/NPC/AbyssGaze");
    private static final Pattern ENTRANCE =
            Pattern.compile("(?s)<!--.*?-->|Script (HeartInfinity\\w+|AbyssGaze enter_seed)");

    @ParameterizedTest(name = "stage {0}: {1}")
    @CsvSource(
            nullValues = "nowhere",
            value = {
                "1, nowhere",
                "2, HeartInfinityAttack",
                "3, AbyssGaze enter_seed",
                "4, nowhere",
                "5, HeartInfinityDefence"
            })
    void gatekeeper_shouldLeadToTheRunOfTheStage(int stage, String expected) throws IOException {
        final AbyssGaze script = mock(AbyssGaze.class, CALLS_REAL_METHODS);
        final Player player = mock(Player.class);
        when(player.getQuestState(anyString())).thenReturn(mock(QuestState.class));

        final String page;
        try (MockedStatic<SeedOfInfinityManager> seed = mockStatic(SeedOfInfinityManager.class)) {
            seed.when(SeedOfInfinityManager::getCurrentStage).thenReturn(stage);
            seed.when(SeedOfInfinityManager::isSeedOpen).thenReturn(stage == 3);
            page = WorldLoopExtension.callInPass(() -> script.onEvent("request_permission", mock(Npc.class), player));
        }

        assertThat(entranceOf(Files.readString(PAGES.resolve(page)))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"true, , 1", "false, 32539-1.htm, 0"})
    void gatekeeper_shouldLeadIntoTheSeedOnlyWhileItIsOpen(boolean open, String expected, int led) {
        final AbyssGaze script = mock(AbyssGaze.class, CALLS_REAL_METHODS);
        final Player player = mock(Player.class);
        when(player.getQuestState(anyString())).thenReturn(mock(QuestState.class));

        try (MockedStatic<SeedOfInfinityManager> seed = mockStatic(SeedOfInfinityManager.class)) {
            seed.when(SeedOfInfinityManager::isSeedOpen).thenReturn(open);

            final String page =
                    WorldLoopExtension.callInPass(() -> script.onEvent("enter_seed", mock(Npc.class), player));

            assertThat(page).isEqualTo(expected);
            seed.verify(() -> SeedOfInfinityManager.teleportInSeed(player), times(led));
        }
    }

    private static String entranceOf(String page) {
        final Matcher matcher = ENTRANCE.matcher(page);
        String entrance = null;
        while (matcher.find()) {
            entrance = matcher.group(1) == null ? entrance : matcher.group(1);
        }
        return entrance;
    }
}
