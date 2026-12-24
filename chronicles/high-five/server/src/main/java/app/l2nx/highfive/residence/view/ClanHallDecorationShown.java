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
package app.l2nx.highfive.residence.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHall;
import lombok.Builder;

/** How a clan hall looks inside, by the functions its clan pays for: each 0 for none, 1 for a plain one, 2 for a rich one. */
@Builder(toBuilder = true)
public record ClanHallDecorationShown(
        int clanHallId, int hp, int mp, int exp, int teleport, int curtains, int items, int support, int platform)
        implements ViewEvent {
    private static final int NONE = 0;
    private static final int PLAIN = 1;
    private static final int RICH = 2;

    public static ClanHallDecorationShown of(AuctionableHall hall) {
        return builder()
                .clanHallId(hall.getId())
                .hp(look(hall, ClanHall.FUNC_RESTORE_HP, 220, 160, 260, 300))
                .mp(look(hall, ClanHall.FUNC_RESTORE_MP, 25, 25, 30, 40))
                .exp(look(hall, ClanHall.FUNC_RESTORE_EXP, 25, 30, 40, 50))
                .teleport(look(hall, ClanHall.FUNC_TELEPORT, 2, 2, 2, 2))
                .curtains(look(hall, ClanHall.FUNC_DECO_CURTAINS, 2, 2, 2, 2))
                .items(look(hall, ClanHall.FUNC_ITEM_CREATE, 3, 3, 3, 3))
                .support(look(hall, ClanHall.FUNC_SUPPORT, 2, 4, 5, 8))
                .platform(look(hall, ClanHall.FUNC_DECO_FRONTPLATEFORM, 2, 2, 2, 2))
                .build();
    }

    /** @param richFrom the level a rich one begins at, for each grade of a clan hall */
    private static int look(AuctionableHall hall, int function, int... richFrom) {
        final int level = hall.getFunction(function) == null
                ? 0
                : hall.getFunction(function).getLevel();
        if (level == 0) {
            return NONE;
        }
        return level < richFrom[hall.getGrade()] ? PLAIN : RICH;
    }
}
