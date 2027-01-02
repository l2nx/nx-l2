/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.mechanics.events;

import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Collection;
import lombok.extern.slf4j.Slf4j;

/**
 * @author UnAfraid, Mobius
 */
@Slf4j
public class EventDispatcher {

    protected EventDispatcher() {}

    public boolean hasListener(EventType type, ListenersContainer container) {
        return Containers.Global().hasListener(type) || ((container != null) && container.hasListener(type));
    }

    /** @return the first answer that is given, {@code null} when no listener gives one */
    public TerminateReturn notifyEvent(IBaseEvent event, ListenersContainer container) {
        // Outside the try: an off-loop call must fail at its caller, not as a lost event in the log.
        WorldPartition.assertOwner();
        try {
            return notifyEventImpl(event, container);
        } catch (Exception e) {
            log.warn("Couldn't notify event {}", event.getClass().getSimpleName(), e);
        }

        return null;
    }

    public void notifyEventAsync(IBaseEvent event, ListenersContainer container) {
        if (event == null) {
            throw new NullPointerException("Event cannot be null!");
        }

        WorldPartition.loop().execute(() -> notifyEvent(event, container));
    }

    private TerminateReturn notifyEventImpl(IBaseEvent event, ListenersContainer container) {
        if (event == null) {
            throw new NullPointerException("Event cannot be null!");
        }

        final TerminateReturn own = container == null ? null : notifyContainer(container, event);
        final TerminateReturn global = notifyContainer(Containers.Global(), event);
        return own == null ? global : own;
    }

    // A listener may unregister itself or others while it runs, so dispatch walks a copy.
    private TerminateReturn notifyContainer(ListenersContainer container, IBaseEvent event) {
        try (Snapshot<AbstractEventListener> copy = ScratchBuffers.empty()) {
            container.collectListeners(event.getType(), copy);
            return copy.isEmpty() ? null : notifyToListeners(copy, event);
        }
    }

    private TerminateReturn notifyToListeners(Collection<AbstractEventListener> listeners, IBaseEvent event) {
        TerminateReturn first = null;
        for (AbstractEventListener listener : listeners) {
            try {
                final TerminateReturn answer = listener.executeEvent(event);
                if (first == null) {
                    first = answer;
                }
            } catch (Exception e) {
                log.warn(
                        "Exception during notification of event: {} listener: {}",
                        event.getClass().getSimpleName(),
                        listener.getClass().getSimpleName(),
                        e);
            }
        }

        return first;
    }

    public static EventDispatcher getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final EventDispatcher INSTANCE = new EventDispatcher();
    }
}
