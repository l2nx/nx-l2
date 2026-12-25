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
package app.l2nx.highfive.scripts.handlers.chat.commands.user;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IUserCommandHandler;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.rank.Ranks;

/**
 * Olympiad Stat user command.
 * @author kamy, Zoey76
 */
public class OlympiadStat implements IUserCommandHandler {
    private static final int[] COMMAND_IDS = {109};

    @Override
    public boolean onCommand(int id, Player player) {
        if (!GameSettings.OLYMPIAD.get().enabled()) {
            player.tell(MessageKey.THE_GRAND_OLYMPIAD_GAMES_ARE_NOT_CURRENTLY_IN_PROGRESS);
            return false;
        }

        if (id != COMMAND_IDS[0]) {
            return false;
        }

        int nobleObjId = player.getObjectId();
        final WorldObject target = player.getTarget();
        if (target != null) {
            if (target.isPlayer() && Ranks.isNoble(target.asPlayer())) {
                nobleObjId = target.getObjectId();
            } else {
                player.tell(MessageKey.THIS_COMMAND_CAN_ONLY_BE_USED_BY_A_NOBLESSE);
                return false;
            }
        } else if (!Ranks.isNoble(player)) {
            player.tell(MessageKey.THIS_COMMAND_CAN_ONLY_BE_USED_BY_A_NOBLESSE);
            return false;
        }

        final MessageShownBuilder sm = MessageShown.builder(
                MessageKey
                        .FOR_THE_CURRENT_GRAND_OLYMPIAD_YOU_HAVE_PARTICIPATED_IN_S1_MATCH_ES_S2_WIN_S_AND_S3_DEFEAT_S_YOU_CURRENTLY_HAVE_S4_OLYMPIAD_POINT_S);
        sm.number(Olympiad.getInstance().getCompetitionDone(nobleObjId));
        sm.number(Olympiad.getInstance().getCompetitionWon(nobleObjId));
        sm.number(Olympiad.getInstance().getCompetitionLost(nobleObjId));
        sm.number(Olympiad.getInstance().getNoblePoints(nobleObjId));
        player.tell(sm.build());

        final MessageShownBuilder sm2 = MessageShown.builder(
                MessageKey
                        .YOU_HAVE_S1_MATCH_ES_REMAINING_THAT_YOU_CAN_PARTICIPATE_IN_THIS_WEEK_S2_1_VS_1_CLASS_MATCHES_S3_1_VS_1_MATCHES_S4_3_VS_3_TEAM_MATCHES);
        sm2.number(Olympiad.getInstance().getRemainingWeeklyMatches(nobleObjId));
        sm2.number(Olympiad.getInstance().getRemainingWeeklyMatchesClassed(nobleObjId));
        sm2.number(Olympiad.getInstance().getRemainingWeeklyMatchesNonClassed(nobleObjId));
        sm2.number(Olympiad.getInstance().getRemainingWeeklyMatchesTeam(nobleObjId));
        player.tell(sm2.build());
        return true;
    }

    @Override
    public int[] getCommandList() {
        return COMMAND_IDS;
    }
}
