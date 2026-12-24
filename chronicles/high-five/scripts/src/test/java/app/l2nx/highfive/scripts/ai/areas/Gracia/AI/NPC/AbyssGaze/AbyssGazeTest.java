/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.AbyssGaze;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AbyssGazeTest {
    private static final int ABYSS_GAZE = 32_539;
    private static final Path PAGES = Path.of("data/scripts/ai/areas/Gracia/AI/NPC/AbyssGaze");
    private static final Pattern ENTRANCE =
            Pattern.compile("(?s)<!--.*?-->|Script (HeartInfinity\\w+|AbyssGaze enter_seed)");

    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new AbyssGaze(new SeedOfInfinity()));
        player = play.player();
    }

    @AfterEach
    void closePlay() {
        play.close();
    }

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
        GraciaSeedsFixture.infinityIsAt(stage);

        play.click(player, ABYSS_GAZE, "request_permission");

        final Path page = Path.of(play.pagesOf(player).getFirst()).getFileName();
        assertThat(entranceOf(Files.readString(PAGES.resolve(page)))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"3, 0, 1", "4, 1, 0"})
    void gatekeeper_shouldLeadIntoTheSeedOnlyWhileItIsOpen(int stage, int pages, int led) {
        GraciaSeedsFixture.infinityIsAt(stage);

        play.click(player, ABYSS_GAZE, "enter_seed");

        assertThat(play.pagesOf(player)).hasSize(pages);
        verify(player, times(led)).teleToLocation(any(Location.class), eq(false));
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
