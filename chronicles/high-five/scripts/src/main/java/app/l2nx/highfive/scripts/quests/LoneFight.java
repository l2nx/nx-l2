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
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.entity.actor.Player;

/**
 * One player against one monster, kept on the monster. It is won by who has struck the first blow and every one after it, each as the
 * quest wants it. Only the blows of those who have the quest are told to it.
 */
public final class LoneFight {
    /** 0 before the first blow. */
    private int fighter;

    private boolean spoiled;

    /**
     * @param fair whether the blow was as the quest wants it, for one with its weapon
     * @return whether it was the first one
     */
    public boolean strike(Player player, boolean fair) {
        final boolean first = fighter == 0;
        if (first) {
            fighter = player.getObjectId();
        }
        if (!fair || (fighter != player.getObjectId())) {
            spoiled = true;
        }
        return first;
    }

    public boolean isWonBy(Player player) {
        return !spoiled && (fighter == player.getObjectId());
    }
}
