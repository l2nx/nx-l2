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
package app.l2nx.highfive.chat;

import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.entity.actor.Player;

/** The faction filter of chat: neither rule filters anyone unless faction-specific chat is on. */
public final class ChatRules {
    private ChatRules() {}

    /** A sender without a faction is heard by nobody while faction-specific chat is on. */
    public static boolean sameFactionOrNone(Player sender, Player receiver) {
        return !factionSpecificChat()
                || (sender.isGood() && receiver.isGood())
                || (sender.isEvil() && receiver.isEvil());
    }

    /** A player without a faction opposes nobody. */
    public static boolean opposingFactions(Player sender, Player receiver) {
        return factionSpecificChat()
                && ((sender.isGood() && receiver.isEvil()) || (sender.isEvil() && receiver.isGood()));
    }

    private static boolean factionSpecificChat() {
        return FactionSystemConfig.FACTION_SYSTEM_ENABLED && FactionSystemConfig.FACTION_SPECIFIC_CHAT;
    }
}
