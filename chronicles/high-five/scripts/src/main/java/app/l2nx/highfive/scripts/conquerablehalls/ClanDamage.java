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
package app.l2nx.highfive.scripts.conquerablehalls;

import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallBattle;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** How much each clan has hurt the lord of a hall in one siege. */
public final class ClanDamage implements HallBattle {
    private final Map<Clan, Long> byClan = new LinkedHashMap<>();

    public void add(Clan clan, int damage) {
        byClan.merge(clan, (long) damage, Long::sum);
    }

    public Optional<Clan> most() {
        return byClan.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
    }
}
