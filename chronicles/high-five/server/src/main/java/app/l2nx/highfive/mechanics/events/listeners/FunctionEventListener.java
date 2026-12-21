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
package app.l2nx.highfive.mechanics.events.listeners;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.returns.AbstractEventReturn;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;

/**
 * Function event listener provides callback operation with return object possibility.
 * @author UnAfraid
 */
@Slf4j
@SingleWriter
public class FunctionEventListener extends AbstractEventListener {
    private final Function<IBaseEvent, ? extends AbstractEventReturn> callback;

    @SuppressWarnings("unchecked")
    public FunctionEventListener(
            ListenersContainer container,
            EventType type,
            Function<? extends IBaseEvent, ? extends AbstractEventReturn> callback,
            Object owner) {
        super(container, type, owner);
        this.callback = (Function<IBaseEvent, ? extends AbstractEventReturn>) callback;
    }

    @Override
    public <R extends AbstractEventReturn> R executeEvent(IBaseEvent event, Class<R> returnBackClass) {
        WorldPartition.assertOwner();
        try {
            return returnBackClass.cast(callback.apply(event));
        } catch (Exception e) {
            log.warn("Error while invoking {} on {}", event, getOwner(), e);
        }

        return null;
    }
}
