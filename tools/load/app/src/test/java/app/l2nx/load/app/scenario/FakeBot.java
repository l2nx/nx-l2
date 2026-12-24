/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.model.LoadBotIdentity;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.model.Union;
import app.l2nx.load.bot.observation.DoorSeen;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.bot.observation.PartyMemberShown;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class FakeBot implements LoadBotView {
    final Map<Integer, ObjectSeen> visible = new LinkedHashMap<>();
    final Map<Integer, DoorSeen> doors = new LinkedHashMap<>();
    final List<PartyMemberShown> party = new ArrayList<>();
    Union invitation;
    final Map<IntentKind, Long> failed = new EnumMap<>(IntentKind.class);
    final Set<IntentKind> waiting = EnumSet.noneOf(IntentKind.class);
    Position position;
    boolean dead;
    boolean casting;
    boolean raiseOffered;
    int mp = 1_000;
    double runSpeed = 120;
    int index;
    int lastFailedTarget;

    FakeBot(Position position) {
        this.position = position;
    }

    void see(ObjectSeen seen) {
        visible.put(seen.objectId(), seen);
    }

    @Override
    public LoadBotIdentity identity() {
        return LoadBotIdentity.builder()
                .index(index)
                .account("load" + index)
                .password("secret")
                .build();
    }

    @Override
    public LoadBotState state() {
        return LoadBotState.IN_GAME;
    }

    @Override
    public int selfObjectId() {
        return 1;
    }

    @Override
    public Position position() {
        return position;
    }

    @Override
    public double runSpeed() {
        return runSpeed;
    }

    @Override
    public int hp() {
        return 1_000;
    }

    @Override
    public int mp() {
        return mp;
    }

    @Override
    public boolean dead() {
        return dead;
    }

    @Override
    public Union invitation() {
        return invitation;
    }

    @Override
    public boolean inClan() {
        return false;
    }

    @Override
    public Collection<ObjectSeen> visibleObjects() {
        return visible.values();
    }

    @Override
    public ObjectSeen visibleObject(int objectId) {
        return visible.get(objectId);
    }

    @Override
    public Collection<PartyMemberShown> party() {
        return party;
    }

    @Override
    public boolean raiseOffered() {
        return raiseOffered;
    }

    @Override
    public boolean casting() {
        return casting;
    }

    @Override
    public DoorSeen door(int doorId) {
        return doors.get(doorId);
    }

    @Override
    public long failedIntents(IntentKind kind) {
        return failed.getOrDefault(kind, 0L);
    }

    @Override
    public int lastFailedTarget() {
        return lastFailedTarget;
    }

    @Override
    public boolean waiting(IntentKind kind) {
        return waiting.contains(kind);
    }
}
