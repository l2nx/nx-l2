/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.RaidbossInfo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.model.RadarMarkers;
import app.l2nx.highfive.message.model.RadarMarkers.Marker;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.script.ScriptPlay;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RaidbossInfoTest {
    private static final int GUILDSMAN = 31_729;
    private static final int BOSS = 25_001;

    private static final Path GUILDSMEN_PAGES = Path.of("data/html/adventurer_guildsman");
    private static final Path SCRIPT_PAGES = Path.of("data/scripts/custom/RaidbossInfo");
    private static final Path NPCS = Path.of("data/stats/npcs");
    private static final Pattern BOSS_LINK = Pattern.compile("Script RaidbossInfo (\\d+)\"");
    private static final Pattern RAID_BOSS = Pattern.compile("<npc id=\"(\\d+)\"[^>]* type=\"RaidBoss\"");

    private final RaidBossSpawnManager bosses = mock(RaidBossSpawnManager.class);

    @Nested
    class Guildsmen {
        @Test
        void everyGuildsmanWhosePageNamesTheScript_shouldAnswer() {
            final List<Integer> guildsmen = files(GUILDSMEN_PAGES)
                    .filter(page -> read(page).contains("Script RaidbossInfo\""))
                    .map(page -> Integer.valueOf(page.getFileName().toString().replace(".htm", "")))
                    .toList();
            assertThat(guildsmen).hasSize(76);

            try (ScriptPlay play = new ScriptPlay(new RaidbossInfo(bosses))) {
                final Player player = play.player();

                guildsmen.forEach(guildsman -> play.talk(player, guildsman));

                assertThat(play.pagesOf(player)).hasSize(76).containsOnly("info.htm");
            }
        }
    }

    @Nested
    class Links {
        @Test
        void page_shouldOpen_forEachRangeOfLevels() {
            final String[] pages = files(SCRIPT_PAGES)
                    .map(page -> page.getFileName().toString())
                    .filter(page -> page.startsWith("level"))
                    .toArray(String[]::new);

            try (ScriptPlay play = new ScriptPlay(new RaidbossInfo(bosses))) {
                final Player player = play.player();

                Stream.of(pages).forEach(page -> play.click(player, GUILDSMAN, page));

                assertThat(play.pagesOf(player)).hasSize(7).containsExactly(pages);
            }
        }

        @Test
        void everyBossOfThePages_shouldBeShownOnTheMap() {
            final List<Integer> linked = numbers(SCRIPT_PAGES, BOSS_LINK);
            when(bosses.bossIds()).thenReturn(numbers(NPCS, RAID_BOSS));
            when(bosses.placeOf(anyInt())).thenAnswer(call -> new Location(call.getArgument(0), 2, 3));

            try (ScriptPlay play = new ScriptPlay(new RaidbossInfo(bosses))) {
                final Player player = play.player();
                final Npc guildsman = play.npc(GUILDSMAN);

                linked.forEach(boss -> play.click(player, guildsman, String.valueOf(boss)));

                assertThat(markersOf(player))
                        .containsExactlyInAnyOrderElementsOf(linked.stream()
                                .map(boss -> Marker.builder().x(boss).y(2).z(3).build())
                                .toList());
                assertThat(play.pagesOf(player)).isEmpty();
            }
        }

        @Test
        void boss_shouldGiveNoAnswer_whenItHasNoSpawn() {
            when(bosses.bossIds()).thenReturn(List.of(BOSS));
            when(bosses.placeOf(BOSS)).thenReturn(null);

            try (ScriptPlay play = new ScriptPlay(new RaidbossInfo(bosses))) {
                final Player player = play.player();

                play.click(player, GUILDSMAN, String.valueOf(BOSS));

                assertThat(markersOf(player)).isEmpty();
                assertThat(play.pagesOf(player)).isEmpty();
            }
        }
    }

    private static List<Marker> markersOf(Player player) {
        return WorldLoopExtension.callInPass(() -> {
            final RadarMarkers marked = RadarMarkers.KEY.get(player);
            return marked == null ? List.of() : List.copyOf(marked.getMarkers());
        });
    }

    private static List<Integer> numbers(Path folder, Pattern pattern) {
        return files(folder)
                .flatMap(file -> pattern.matcher(read(file)).results())
                .map(found -> Integer.valueOf(found.group(1)))
                .toList();
    }

    private static Stream<Path> files(Path folder) {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(Files::isRegularFile).sorted().toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
