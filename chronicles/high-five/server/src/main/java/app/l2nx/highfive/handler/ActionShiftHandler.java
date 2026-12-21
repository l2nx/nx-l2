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
package app.l2nx.highfive.handler;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.EnumMap;
import java.util.Map;

/**
 * @author UnAfraid
 */
@SingleWriter
public class ActionShiftHandler implements IHandler<IActionShiftHandler, InstanceType> {
    private final Map<InstanceType, IActionShiftHandler> actionsShift;

    protected ActionShiftHandler() {
        actionsShift = new EnumMap<>(InstanceType.class);
    }

    @Override
    public void registerHandler(IActionShiftHandler handler) {
        WorldPartition.assertOwner();
        ScriptManager.getInstance().checkNotStaging("A handler registration");
        actionsShift.put(handler.getInstanceType(), handler);
    }

    @Override
    public void removeHandler(IActionShiftHandler handler) {
        WorldPartition.assertOwner();
        actionsShift.remove(handler.getInstanceType());
    }

    @Override
    public IActionShiftHandler getHandler(InstanceType iType) {
        WorldPartition.assertOwner();
        IActionShiftHandler result = null;
        for (InstanceType t = iType; t != null; t = t.getParent()) {
            result = actionsShift.get(t);
            if (result != null) {
                break;
            }
        }

        return result;
    }

    @Override
    public int size() {
        WorldPartition.assertOwner();
        return actionsShift.size();
    }

    public static ActionShiftHandler getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ActionShiftHandler INSTANCE = new ActionShiftHandler();
    }
}
