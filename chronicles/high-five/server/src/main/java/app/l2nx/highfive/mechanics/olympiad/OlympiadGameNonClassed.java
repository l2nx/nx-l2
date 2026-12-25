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
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.item.ItemAmount;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;

/**
 * @author DS
 */
@SingleWriter
public class OlympiadGameNonClassed extends OlympiadGameNormal {
    OlympiadGameNonClassed(int id, Participant[] opponents) {
        super(id, opponents);
    }

    @Override
    public CompetitionType getType() {
        WorldPartition.assertOwner();
        return CompetitionType.NON_CLASSED;
    }

    @Override
    protected int getDivider() {
        return GameSettings.OLYMPIAD.get().points().dividerNonClassed();
    }

    @Override
    protected List<ItemAmount> getReward() {
        return GameSettings.OLYMPIAD.get().rewards().nonClassed();
    }

    @Override
    protected String getWeeklyMatchType() {
        return COMP_DONE_WEEK_NON_CLASSED;
    }

    protected static OlympiadGameNonClassed createGame(int id) {
        final Participant[] opponents = OlympiadManager.getInstance().takeNonClassedOpponents();
        return opponents == null ? null : new OlympiadGameNonClassed(id, opponents);
    }
}
