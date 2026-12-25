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
package app.l2nx.highfive.vehicle;

import app.l2nx.highfive.entity.Location;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FerryDock {
    TALKING_ISLAND(new Location(-96622, 261660, -3610), new Location(-96777, 258970, -3623)),
    GLUDIN(new Location(-95686, 150514, -3610), new Location(-90015, 150422, -3610)),
    GIRAN(new Location(48950, 190613, -3610), new Location(46763, 187041, -3451)),
    RUNE(new Location(34381, -37680, -3610), new Location(34513, -38009, -3640)),
    PRIMEVAL_ISLE(new Location(10342, -27279, -3610), new Location(10447, -24982, -3664)),
    INNADRIL(new Location(111264, 226240, -3610), new Location(107092, 219098, -3952));

    /** Where the ferry lies. */
    private final Location berth;
    /** Where those without a ticket are put ashore. */
    private final Location pier;
}
