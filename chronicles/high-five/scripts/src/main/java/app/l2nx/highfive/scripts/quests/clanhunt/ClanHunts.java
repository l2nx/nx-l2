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
package app.l2nx.highfive.scripts.quests.clanhunt;

import app.l2nx.highfive.clan.ClanReputation;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.util.LocationUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What the quests have in common that the leader of a clan takes and the whole clan hunts for. */
@Component
@RequiredArgsConstructor
public class ClanHunts {
    private final Quests quests;
    private final Items items;
    private final ClanReputation reputation;

    public static boolean leadsClan(Player player, int minLevel) {
        return leadsClan(player) && (player.getClan().getLevel() >= minLevel);
    }

    public static boolean leadsClan(Player player) {
        return (player.getClan() != null) && player.isClanLeader();
    }

    /**
     * The trophies cannot be handed on, so they go to the leader at once.
     *
     * @return the leader of the clan of who has killed the monster: that player, or one who stands near; {@code null} for none
     */
    public Player leaderOf(Kill kill) {
        final Player killer = kill.player();
        if (leadsClan(killer)) {
            return killer;
        }
        final Player leader = killer.getClan() == null ? null : killer.getClan().getLeaderPlayer();
        return (leader != null) && isBeside(leader, kill) ? leader : null;
    }

    /** The pages ask the leader only to stand there, so one who has fallen in the fight counts too. */
    public static boolean isBeside(Player leader, Kill kill) {
        return (leader == kill.player())
                || LocationUtil.checkIfInRange(GameSettings.PARTY.get().range(), kill.npc(), leader, true);
    }

    /** Takes all trophies of this kind for {@code points}. */
    public void pay(Player leader, int trophy, int points) {
        if (!reputation.buyWithItems(leader, trophy, items.count(leader, trophy), points)) {
            return;
        }
        quests.playMilestone(leader);
        leader.tell(MessageShown.builder(
                        MessageKey
                                .YOU_HAVE_SUCCESSFULLY_COMPLETED_A_CLAN_QUEST_S1_POINTS_HAVE_BEEN_ADDED_TO_YOUR_CLAN_S_REPUTATION_SCORE)
                .number(points)
                .build());
    }
}
