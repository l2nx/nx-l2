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
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import lombok.RequiredArgsConstructor;

/**
 * An answer of several places, as the letters of a password, each given on a page of its own: only after the last one the player learns
 * whether all of them were right.
 */
@RequiredArgsConstructor
public final class Riddle {
    /** One bit for each place. */
    private final QuestCounter rightPlaces;

    private final int places;

    /** @param place from 0; the first one begins a new try */
    public void answer(QuestProgress progress, int place, boolean right) {
        final int others = place == 0 ? 0 : progress.get(rightPlaces) & ~(1 << place);
        progress.set(rightPlaces, right ? others | (1 << place) : others);
    }

    public boolean isSolved(QuestProgress progress) {
        return progress.get(rightPlaces) == (1 << places) - 1;
    }
}
