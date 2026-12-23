/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.form.ZoneCuboid;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Zones and creatures for zone tests; creatures stand at the origin unless moved. */
public final class ZoneTestObjects {
    private ZoneTestObjects() {}

    public static ZoneCuboid boxAroundOrigin() {
        return new ZoneCuboid(-100, 100, -100, 100, -100, 100);
    }

    public static Creature creature(int objectId) {
        final Creature creature = mock(Creature.class);
        when(creature.getObjectId()).thenReturn(objectId);
        return creature;
    }

    public static Player player(int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getCharacterId()).thenReturn(characterId(objectId));
        when(player.isPlayer()).thenReturn(true);
        when(player.isPlayable()).thenReturn(true);
        when(player.controller()).thenReturn(player);
        when(player.isOnline()).thenReturn(true);
        WorldTestObjects.place(player);
        return player;
    }

    /** The persistent id the test players carry: one per handle unless a test reuses the handle. */
    public static UUID characterId(int objectId) {
        return new UUID(0, objectId);
    }

    public static void moveTo(Creature creature, int x, int y, int z) {
        when(creature.getX()).thenReturn(x);
        when(creature.getY()).thenReturn(y);
        when(creature.getZ()).thenReturn(z);
    }

    public static final class RecordingZone extends ZoneType {
        public final List<String> events = new ArrayList<>();

        public RecordingZone(int id) {
            this(id, boxAroundOrigin());
        }

        public RecordingZone(int id, ZoneCuboid shape) {
            super(id);
            setZone(shape);
        }

        @Override
        protected void onEnter(Creature creature) {
            events.add("enter " + creature.getObjectId());
        }

        @Override
        protected void onExit(Creature creature) {
            events.add("exit " + creature.getObjectId());
        }
    }
}
