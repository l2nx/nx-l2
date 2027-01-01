/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers.games;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** The page of a manager and the arena it registers for, as the datapack has them. */
class UndergroundColiseumPagesTest {
    private static final int ARENA_OF_ALL_LEVELS = 5;
    private static final Pattern LINK = Pattern.compile("_((?:register|listTeams|bestTeam) \\d+)\"");

    private record Arena(int id, int minLevel, int maxLevel, int curator) {
        String page() throws IOException {
            return Files.readString(Path.of("data/html/undergroundColiseum/" + curator + ".htm"));
        }
    }

    static Stream<Arena> arenas() throws Exception {
        final NodeList arenas = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new File("data/UndergroundColiseum.xml"))
                .getElementsByTagName("arena");
        return IntStream.range(0, arenas.getLength())
                .mapToObj(i -> (Element) arenas.item(i))
                .map(arena -> new Arena(
                        number(arena, "id"),
                        number(arena, "minLvl"),
                        number(arena, "maxLvl"),
                        number(arena, "curator")));
    }

    private static int number(Element arena, String attribute) {
        return Integer.parseInt(arena.getAttribute(attribute));
    }

    static Stream<Arena> arenasOfALevelRange() throws Exception {
        return arenas().filter(arena -> arena.id() != ARENA_OF_ALL_LEVELS);
    }

    @ParameterizedTest
    @MethodSource("arenas")
    void page_shouldNameTheArenaOfItsManager(Arena arena) throws IOException {
        final List<String> actual =
                LINK.matcher(arena.page()).results().map(link -> link.group(1)).toList();

        assertThat(actual)
                .containsExactlyInAnyOrder(
                        "register " + arena.id(), "listTeams " + arena.id(), "bestTeam " + arena.id());
    }

    @ParameterizedTest
    @MethodSource("arenasOfALevelRange")
    void page_shouldNameTheLevelsOfTheArena(Arena arena) throws IOException {
        assertThat(arena.page()).contains("level " + arena.minLevel() + "-" + arena.maxLevel());
    }
}
