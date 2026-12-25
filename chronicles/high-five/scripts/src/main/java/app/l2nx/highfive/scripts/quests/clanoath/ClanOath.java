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
package app.l2nx.highfive.scripts.quests.clanoath;

import app.l2nx.highfive.script.Script;
import java.util.List;
import lombok.Builder;

/**
 * What differs between the quests for the armor of the Clan Academy.
 *
 * @param otherQuest the one of the two that is closed to who takes this one
 */
@Builder(toBuilder = true)
public record ClanOath(
        int questId,
        Class<? extends Script> otherQuest,
        String otherUnderWayPage,
        String otherDonePage,
        int smith,
        List<Integer> lizardmen,
        int blood,
        int araneid,
        int leg) {}
