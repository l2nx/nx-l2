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
package app.l2nx.highfive.mechanics.olympiad;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.item.ItemAmount;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;

/**
 * @author DS
 */
@SingleWriter
public class OlympiadGameClassed extends OlympiadGameNormal {
    private OlympiadGameClassed(int id, Participant[] opponents) {
        super(id, opponents);
    }

    @Override
    public CompetitionType getType() {
        WorldPartition.assertOwner();
        return CompetitionType.CLASSED;
    }

    @Override
    protected int getDivider() {
        return GameSettings.OLYMPIAD.get().points().dividerClassed();
    }

    @Override
    protected List<ItemAmount> getReward() {
        return GameSettings.OLYMPIAD.get().rewards().classed();
    }

    @Override
    protected String getWeeklyMatchType() {
        return COMP_DONE_WEEK_CLASSED;
    }

    protected static OlympiadGameClassed createGame(int id, IntList readyClassIds) {
        while (!readyClassIds.isEmpty()) {
            final int index = ClockBridge.random().nextInt(readyClassIds.size());
            final Participant[] opponents =
                    OlympiadManager.getInstance().takeClassedOpponents(readyClassIds.getInt(index));
            if (opponents == null) {
                readyClassIds.removeInt(index);
                continue;
            }

            return new OlympiadGameClassed(id, opponents);
        }

        return null;
    }
}
