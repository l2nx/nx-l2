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
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripting.ScriptEngine;
import java.util.HashMap;
import java.util.Map;

/**
 * @author BiggBoss
 */
@SingleWriter
public class EffectHandler implements IHandler<Class<? extends AbstractEffect>, String> {
    private final Map<String, Class<? extends AbstractEffect>> handlers;

    protected EffectHandler() {
        handlers = new HashMap<>();
    }

    @Override
    public void registerHandler(Class<? extends AbstractEffect> handler) {
        WorldPartition.assertOwner();
        ScriptManager.getInstance().checkNotStaging("A handler registration");
        handlers.put(handler.getSimpleName(), handler);
    }

    @Override
    public void removeHandler(Class<? extends AbstractEffect> handler) {
        WorldPartition.assertOwner();
        handlers.remove(handler.getSimpleName());
    }

    @Override
    public Class<? extends AbstractEffect> getHandler(String name) {
        WorldPartition.assertOwner();
        return handlers.get(name);
    }

    @Override
    public int size() {
        WorldPartition.assertOwner();
        return handlers.size();
    }

    public void executeScript() {
        WorldPartition.assertOwner();
        try {
            ScriptEngine.getInstance().executeScript(ScriptEngine.EFFECT_MASTER_HANDLER);
        } catch (Exception e) {
            throw new Error("Problems while running EffectMansterHandler", e);
        }
    }

    private static class SingletonHolder {
        protected static final EffectHandler INSTANCE = new EffectHandler();
    }

    public static EffectHandler getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }
}
