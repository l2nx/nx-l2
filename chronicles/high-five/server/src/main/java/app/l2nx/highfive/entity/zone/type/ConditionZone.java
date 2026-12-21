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
package app.l2nx.highfive.entity.zone.type;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * @author UnAfraid
 */
@SingleWriter
public class ConditionZone extends ZoneType {
    private boolean NO_ITEM_DROP = false;
    private boolean NO_BOOKMARK = false;

    public ConditionZone(int id) {
        super(id);
    }

    @Override
    public void setParameter(String name, String value) {
        WorldPartition.assertOwner();
        if (name.equalsIgnoreCase("NoBookmark")) {
            NO_BOOKMARK = Boolean.parseBoolean(value);
        } else if (name.equalsIgnoreCase("NoItemDrop")) {
            NO_ITEM_DROP = Boolean.parseBoolean(value);
        } else {
            super.setParameter(name, value);
        }
    }

    @Override
    protected void onEnter(Creature creature) {
        if (creature.isPlayer()) {
            if (NO_BOOKMARK) {
                creature.setInsideZone(ZoneId.NO_BOOKMARK, true);
            }

            if (NO_ITEM_DROP) {
                creature.setInsideZone(ZoneId.NO_ITEM_DROP, true);
            }
        }
    }

    @Override
    protected void onExit(Creature creature) {
        if (creature.isPlayer()) {
            if (NO_BOOKMARK) {
                creature.setInsideZone(ZoneId.NO_BOOKMARK, false);
            }

            if (NO_ITEM_DROP) {
                creature.setInsideZone(ZoneId.NO_ITEM_DROP, false);
            }
        }
    }
}
