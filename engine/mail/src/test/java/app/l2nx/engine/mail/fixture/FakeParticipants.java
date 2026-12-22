/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail.fixture;

import app.l2nx.engine.core.persistence.aggregate.AggregateHolds;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.mail.MailActor;
import app.l2nx.engine.mail.MailParticipants;
import app.l2nx.engine.mail.ParticipantState;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/** Characters in a world whose loop runs work at once on the caller. */
public final class FakeParticipants implements MailParticipants, AggregateHolds {
    public static final ParticipantState IN_TOWN =
            ParticipantState.builder().peaceZone(true).tradeAllowed(true).build();

    private final Map<UUID, MailActor> online = new HashMap<>();
    private final Map<Integer, ParticipantState> states = new HashMap<>();
    private final Set<UUID> inFlight = ConcurrentHashMap.newKeySet();
    private final Set<List<Object>> refusals = new HashSet<>();
    private final Set<UUID> loading = new HashSet<>();
    private final Set<Integer> outOfWorld = new HashSet<>();
    private Executor loop = Runnable::run;

    public enum Departure {
        LOGGED_OUT,
        /** Still in memory: before world entry, or while its logout save is tried again. */
        STILL_LOADED
    }

    public MailActor enter(UUID characterId, int handle, String name) {
        final MailActor actor = MailActor.builder()
                .characterHandle(handle)
                .characterId(characterId)
                .name(name)
                .port(new RecordingPort())
                .build();
        online.put(characterId, actor);
        states.put(handle, IN_TOWN);
        outOfWorld.remove(handle);
        return actor;
    }

    public void leave(UUID characterId) {
        online.remove(characterId);
    }

    public void depart(UUID characterId, Departure departure) {
        switch (departure) {
            case LOGGED_OUT -> leave(characterId);
            case STILL_LOADED -> outOfWorld.add(online.get(characterId).characterHandle());
        }
    }

    public void state(int handle, ParticipantState state) {
        states.put(handle, state);
    }

    public void refuseMail(String receiverName, UUID senderId) {
        refusals.add(List.of(receiverName, senderId));
    }

    public void loop(Executor loop) {
        this.loop = loop;
    }

    public boolean inFlight(UUID characterId) {
        return inFlight.contains(characterId);
    }

    public static RecordingPort port(MailActor actor) {
        return (RecordingPort) actor.port();
    }

    @Override
    public ContextResolver<MailActor> context() {
        return new ContextResolver<>() {
            @Override
            public String name() {
                return "mail-test";
            }

            @Override
            public MailActor resolve(Session session) {
                return null;
            }
        };
    }

    @Override
    public Executor loop() {
        return loop;
    }

    @Override
    public Optional<ParticipantState> state(int characterHandle) {
        return outOfWorld.contains(characterHandle)
                ? Optional.empty()
                : Optional.of(states.getOrDefault(characterHandle, IN_TOWN));
    }

    public void startLoading(UUID characterId) {
        loading.add(characterId);
    }

    public void loaded(UUID characterId) {
        loading.remove(characterId);
    }

    @Override
    public boolean loading(UUID characterId) {
        return loading.contains(characterId);
    }

    @Override
    public Optional<MailActor> online(UUID characterId) {
        return Optional.ofNullable(online.get(characterId));
    }

    @Override
    public boolean refusesMailFrom(String receiverName, UUID senderId) {
        return refusals.contains(List.of(receiverName, senderId));
    }

    /** Another write of the character runs until {@link #end}. */
    public void occupy(UUID characterId) {
        inFlight.add(characterId);
    }

    @Override
    public void hold(Set<UUID> characterIds, Runnable held, Runnable refused) {
        if (characterIds.stream().anyMatch(inFlight::contains)) {
            refused.run();
            return;
        }
        inFlight.addAll(characterIds);
        held.run();
    }

    @Override
    public void end(Set<UUID> characterIds) {
        if (!inFlight.containsAll(characterIds)) {
            throw new IllegalStateException("No transaction in flight for one of " + characterIds);
        }
        inFlight.removeAll(characterIds);
    }
}
