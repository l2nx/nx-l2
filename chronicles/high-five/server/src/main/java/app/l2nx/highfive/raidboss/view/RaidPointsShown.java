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
package app.l2nx.highfive.raidboss.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.RaidBossPointsManager;
import java.util.List;
import java.util.stream.Stream;

/** The points a player has for raid bosses, and its place among all. */
public record RaidPointsShown(int rank, int total, List<Boss> bosses) implements ViewEvent {
    public record Boss(int npcId, int points) {}

    public static RaidPointsShown of(Player player) {
        final RaidBossPointsManager manager = RaidBossPointsManager.getInstance();
        final int handle = player.getObjectId();
        return new RaidPointsShown(
                manager.calculateRanking(handle),
                manager.getPointsByOwnerId(handle),
                Stream.ofNullable(manager.getList(player))
                        .flatMap(points -> points.entrySet().stream())
                        .map(entry -> new Boss(entry.getKey(), entry.getValue()))
                        .toList());
    }
}
