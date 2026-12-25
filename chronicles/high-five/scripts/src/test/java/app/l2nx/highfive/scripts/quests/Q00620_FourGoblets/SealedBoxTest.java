/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00620_FourGoblets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class SealedBoxTest {
    private static final int NEVER = 999;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Queue<Integer> draws = new ArrayDeque<>();
    private MockedStatic<ClockBridge> clock;

    @BeforeEach
    void bindChance() {
        when(random.nextInt(anyInt())).thenAnswer(_ -> draws.remove());
        clock = mockStatic(ClockBridge.class);
        clock.when(ClockBridge::random).thenReturn(random);
    }

    @AfterEach
    void releaseChance() {
        clock.close();
    }

    @Test
    void box_shouldBeOfOneOfFiveKinds_andTheFirstHasAdenaAlways() {
        final List<Integer> bounds = new ArrayList<>();
        doAnswer(call -> {
                    bounds.add(call.getArgument(0));
                    return bounds.size() == 1 ? 0 : NEVER;
                })
                .when(random)
                .nextInt(anyInt());

        assertThat(open()).containsExactly("57x10000");
        assertThat(bounds.getFirst()).isEqualTo(5);
    }

    /**
     * @param first whether it is the first find of the kind; the other one is left out of the box
     * @param table the upper border of the draws and the item with its count, one after the other
     */
    @ParameterizedTest(name = "kind {0}, first {1}")
    @CsvSource({
        "1, true, 848, 43:1884x42 66:1895x36 184:1876x4 250:1881x6 287:5549x8 484:1874x1 681:1889x1 "
                + "799:1877x1 902:1894x1 1000:4043x1",
        "1, false, 323, 335:1888x1 556:4040x1 725:1890x1 872:5550x1 962:1893x1 986:4046x1 1000:4048x1",
        "2, true, 847, 148:1878x8 175:1882x24 273:1879x4 322:1880x6 357:1885x6 554:1875x1 685:1883x1 "
                + "803:5220x1 901:4039x1 1000:4044x1",
        "2, false, 251, 350:1887x1 587:4042x1 798:1886x1 922:4041x1 966:1892x1 996:1891x1 1000:4047x1",
        "3, true, 31, 223:730x1 893:948x1 1000:960x1",
        "3, false, 5, 202:729x1 928:947x1 1000:959x1",
        "4, true, 329, 88:6698x1 185:6699x1 238:6700x1 262:6701x1 292:6702x1 356:6703x1 420:6704x1 "
                + "482:6705x1 554:6706x1 576:6707x1 640:6708x1 704:6709x1 777:6710x1 799:6711x1 863:6712x1 "
                + "927:6713x1 1000:6714x1",
        "4, false, 54, 100:6688x1 198:6689x1 298:6690x1 398:6691x1 499:7579x1 601:6693x1 703:6694x1 "
                + "801:6695x1 902:6696x1 1000:6697x1"
    })
    void find_shouldBeInTheBox_byItsChanceAndItsTable(int kind, boolean first, int boxesOfThousand, String table) {
        int from = 0;
        for (String row : table.split(" ")) {
            final String[] parts = row.split(":");
            final int below = Integer.parseInt(parts[0]);
            assertThat(open(kind, first, boxesOfThousand - 1, from)).containsExactly(parts[1]);
            assertThat(open(kind, first, 0, below - 1)).containsExactly(parts[1]);
            from = below;
        }

        assertThat(from).isEqualTo(1000);
        assertThat(open(kind, first, boxesOfThousand)).isEmpty();
    }

    private List<String> open(int kind, boolean first, Integer... drawsOfTheFind) {
        draws.clear();
        draws.add(kind);
        if (!first) {
            draws.add(NEVER);
        }
        draws.addAll(Arrays.asList(drawsOfTheFind));
        if (first) {
            draws.add(NEVER);
        }
        final List<String> found = open();
        assertThat(draws).isEmpty();
        return found;
    }

    private static List<String> open() {
        return SealedBox.drawTreasure().stream()
                .map(item -> item.getId() + "x" + item.getCount())
                .toList();
    }
}
