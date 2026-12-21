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

/**
 * @author UnAfraid
 */
@SingleWriter
public abstract class AbstractEventListener {
    // Fixed at construction: the container orders a listener by priority when it is added.
    private final int priority;

    // Changes only when the container is replaced by its successor (a reloaded zone), so unregisterMe still finds it.
    private ListenersContainer container;

    private final EventType type;
    private final Object owner;

    public AbstractEventListener(ListenersContainer container, EventType type, Object owner) {
        this(container, type, owner, 0);
    }

    protected AbstractEventListener(ListenersContainer container, EventType type, Object owner, int priority) {
        this.priority = priority;
        this.container = container;
        this.type = type;
        this.owner = owner;
    }

    public int getPriority() {
        WorldPartition.assertOwner();
        return priority;
    }

    public ListenersContainer getContainer() {
        WorldPartition.assertOwner();
        return container;
    }

    public EventType getType() {
        WorldPartition.assertOwner();
        return type;
    }

    public Object getOwner() {
        WorldPartition.assertOwner();
        return owner;
    }

    public abstract <R extends AbstractEventReturn> R executeEvent(IBaseEvent event, Class<R> returnBackClass);

    public AbstractEventListener rebind(ListenersContainer successor) {
        WorldPartition.assertOwner();
        container = successor;
        return this;
    }

    public void unregisterMe() {
        WorldPartition.assertOwner();
        container.removeListener(this);
    }
}
