/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.scripts.ai.others.CastleChamberlain;

import app.l2nx.highfive.residence.CastlePart;
import java.util.List;
import java.util.Map;
import lombok.Getter;

/** The order of the door groups, and of the doors in each, is that of the links on the pages. */
enum CastleGrounds {
    GLUDIO(
            35100,
            List.of(101, 102),
            List.of(112, 113),
            19210000,
            List.of(List.of(1, 2), List.of(5, 6), List.of(8)),
            parts(List.of(List.of(1, 2)), List.of(List.of(5, 6)), List.of(List.of(3, 4)))),
    DION(
            35142,
            List.of(103),
            List.of(112, 114, 115),
            20220000,
            List.of(List.of(1, 2), List.of(5, 6), List.of(8)),
            parts(List.of(List.of(1, 2)), List.of(List.of(5, 6)), List.of(List.of(3, 4)))),
    GIRAN(
            35184,
            List.of(104),
            List.of(114, 116, 118, 119),
            23220000,
            List.of(List.of(1, 2), List.of(5, 6), List.of(8)),
            parts(List.of(List.of(1, 2)), List.of(List.of(5, 6)), List.of(List.of(3, 4)))),
    OREN(
            35226,
            List.of(105),
            List.of(113, 115, 116, 117),
            22190000,
            List.of(List.of(1, 2), List.of(5, 6), List.of(8)),
            parts(List.of(List.of(1, 2)), List.of(List.of(5, 6)), List.of(List.of(3, 4)))),
    ADEN(
            35274,
            List.of(106, 107),
            List.of(117, 118),
            24180000,
            List.of(
                    List.of(1, 2),
                    List.of(13, 12),
                    List.of(14, 15),
                    List.of(5, 4),
                    List.of(8, 7),
                    List.of(9, 10),
                    List.of(16),
                    List.of(19),
                    List.of(18),
                    List.of(21),
                    List.of(20)),
            parts(
                    List.of(List.of(1, 2)),
                    List.of(List.of(13, 12), List.of(14, 15), List.of(5, 4)),
                    List.of(List.of(11, 6), List.of(3)))),
    INNADRIL(
            35316,
            List.of(108),
            List.of(119),
            23250000,
            List.of(List.of(2, 1), List.of(6, 5), List.of(8)),
            parts(List.of(List.of(2, 1)), List.of(List.of(6, 5)), List.of(List.of(3, 4)))),
    GODDARD(
            35363,
            List.of(109),
            List.of(117, 120),
            24160000,
            List.of(List.of(10, 9), List.of(11, 12), List.of(13, 14), List.of(15, 16)),
            parts(List.of(List.of(10, 9)), List.of(List.of(11, 12), List.of(13, 14)), List.of(List.of(21, 22)))),
    RUNE(
            35509,
            List.of(110),
            List.of(120, 121),
            20160000,
            List.of(List.of(2, 1), List.of(4, 3), List.of(6)),
            parts(List.of(List.of(2, 1)), List.of(List.of(4, 3), List.of(6)), List.of(List.of(7, 8), List.of(9)))),
    SCHUTTGART(
            35555,
            List.of(111),
            List.of(121),
            22130000,
            List.of(List.of(2, 1), List.of(7, 6), List.of(9, 8), List.of(15, 14)),
            parts(List.of(List.of(2, 1)), List.of(List.of(7, 6), List.of(9, 8)), List.of(List.of(5, 4))));

    @Getter
    private final int chamberlain;

    @Getter
    private final List<Integer> ownFortresses;

    @Getter
    private final List<Integer> borderFortresses;

    private final int firstDoor;
    private final List<List<Integer>> gates;
    private final Map<CastlePart, List<List<Integer>>> parts;

    CastleGrounds(
            int chamberlain,
            List<Integer> ownFortresses,
            List<Integer> borderFortresses,
            int firstDoor,
            List<List<Integer>> gates,
            Map<CastlePart, List<List<Integer>>> parts) {
        this.chamberlain = chamberlain;
        this.ownFortresses = ownFortresses;
        this.borderFortresses = borderFortresses;
        this.firstDoor = firstDoor;
        this.gates = gates;
        this.parts = parts;
    }

    private static Map<CastlePart, List<List<Integer>>> parts(
            List<List<Integer>> outerDoors, List<List<Integer>> innerDoors, List<List<Integer>> walls) {
        return Map.of(CastlePart.OUTER_DOOR, outerDoors, CastlePart.INNER_DOOR, innerDoors, CastlePart.WALL, walls);
    }

    List<List<Integer>> gates() {
        return doorsOf(gates);
    }

    List<List<Integer>> doorsOf(CastlePart part) {
        return doorsOf(parts.get(part));
    }

    private List<List<Integer>> doorsOf(List<List<Integer>> groups) {
        return groups.stream()
                .map(group -> group.stream().map(number -> firstDoor + number).toList())
                .toList();
    }
}
