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
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author UnAfraid
 */
@SingleWriter
public class TargetHandler implements IHandler<ITargetTypeHandler, Enum<TargetType>> {
    private final Map<Enum<TargetType>, ITargetTypeHandler> datatable;

    protected TargetHandler() {
        datatable = new HashMap<>();
    }

    @Override
    public void registerHandler(ITargetTypeHandler handler) {
        WorldPartition.assertOwner();
        ScriptManager.getInstance().checkNotStaging("A handler registration");
        datatable.put(handler.getTargetType(), handler);
    }

    @Override
    public void removeHandler(ITargetTypeHandler handler) {
        WorldPartition.assertOwner();
        datatable.remove(handler.getTargetType());
    }

    @Override
    public ITargetTypeHandler getHandler(Enum<TargetType> targetType) {
        WorldPartition.assertOwner();
        return datatable.get(targetType);
    }

    /** @throws IllegalStateException when skills of some type would pick nobody, whoever casts them */
    public void requireEveryType() {
        WorldPartition.assertOwner();
        final List<TargetType> missing = Arrays.stream(TargetType.values())
                .filter(type -> !datatable.containsKey(type))
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("No handler picks the targets of the types " + missing);
        }
    }

    @Override
    public int size() {
        WorldPartition.assertOwner();
        return datatable.size();
    }

    public static TargetHandler getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final TargetHandler INSTANCE = new TargetHandler();
    }
}
