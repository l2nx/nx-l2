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
package app.l2nx.highfive.scripts.quests.stolentotem;

import app.l2nx.highfive.chat.NpcStringId;
import java.util.List;
import lombok.Builder;

/**
 * What makes one theft of a totem from the enemy tribe differ from the others: the course is the same,
 * {@link StolenTotemCourse}.
 *
 * @param messenger who gives the quest; the pages of each NPC are named after it
 * @param guide who wants the totem
 * @param marks of the alliance; the quest is for who has one of them
 * @param enemies a blow against one of them draws the eye of the watcher
 * @param prey the totem in the box
 * @param totem what the guide makes of it, for the quest that follows
 * @param warning what the eye says when it comes
 * @param farewell what the eye says when it goes
 */
@Builder(toBuilder = true)
public record StolenTotem(
        int questId,
        int messenger,
        int guide,
        int box,
        List<Integer> marks,
        List<Integer> enemies,
        int prey,
        int totem,
        NpcStringId warning,
        NpcStringId farewell) {
    String messengerPage(String ending) {
        return messenger + ending;
    }

    String guidePage(String ending) {
        return guide + ending;
    }

    String boxPage(String ending) {
        return box + ending;
    }
}
