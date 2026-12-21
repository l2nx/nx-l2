/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.script;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.mechanics.events.ListenerRegisterType;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Until the quest registers, a listener is only kept: a staged load that fails leaves none in a container. */
@SingleWriter
public class QuestListeners {
    private final List<AbstractEventListener> listeners = new ArrayList<>();
    private final Map<ListenerRegisterType, Set<Integer>> registeredIds = new EnumMap<>(ListenerRegisterType.class);
    private boolean registered;

    public AbstractEventListener add(AbstractEventListener listener) {
        WorldPartition.assertOwner();
        listeners.add(listener);
        if (registered) {
            listener.getContainer().addListener(listener);
        }
        return listener;
    }

    public void register() {
        WorldPartition.assertOwner();
        registered = true;
        listeners.forEach(listener -> listener.getContainer().addListener(listener));
    }

    public void addIds(ListenerRegisterType type, Collection<Integer> ids) {
        WorldPartition.assertOwner();
        registeredIds.computeIfAbsent(type, _ -> new LinkedHashSet<>()).addAll(ids);
    }

    public Set<Integer> getIds(ListenerRegisterType type) {
        WorldPartition.assertOwner();
        final Set<Integer> ids = registeredIds.get(type);
        return ids == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(ids));
    }

    public List<AbstractEventListener> getListeners() {
        WorldPartition.assertOwner();
        return List.copyOf(listeners);
    }

    /** Unregisters every listener; the registered ids stay. */
    public void unregisterAll() {
        WorldPartition.assertOwner();
        final List<AbstractEventListener> snapshot = List.copyOf(listeners);
        listeners.clear();
        snapshot.forEach(AbstractEventListener::unregisterMe);
    }
}
