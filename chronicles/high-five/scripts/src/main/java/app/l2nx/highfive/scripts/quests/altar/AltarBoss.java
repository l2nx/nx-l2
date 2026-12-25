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
package app.l2nx.highfive.scripts.quests.altar;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.script.ServerValue;
import lombok.Builder;

/**
 * A raid boss that comes only when a player calls it at its altar.
 *
 * @param greeting what it says when it comes
 * @param staysUntilKilled else it leaves when nobody has fought it for a while
 * @param farewell what it says then, whether it leaves or stays
 * @param comesAt before that date nobody can call it again
 */
@Builder(toBuilder = true)
public record AltarBoss(
        int npcId,
        Location place,
        NpcStringId greeting,
        boolean staysUntilKilled,
        NpcStringId farewell,
        ServerValue comesAt) {}
