/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.ai.areas.PaganTemple;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * The raid boss of the Pagan Temple. Whoever has slain enough guards opens the altar; after a ritual he can be fought.
 *
 * @author Altur
 */
@RequiredArgsConstructor
public final class AndreasVanHalter implements Script {
    private static final int ANDREAS = 29062;
    private static final int RITUAL_OFFERING = 32038;
    private static final int ALTAR_GATEKEEPER = 32051;
    private static final int CAMERA = 13014;
    private static final Set<Integer> KINDS_OF_THE_RITUAL = Set.of(RITUAL_OFFERING, ALTAR_GATEKEEPER, CAMERA);
    /** Some 20 of them can be reached near the altar, so nobody has to wait until they are back. */
    private static final int[] GUARDS = {22175, 22176, 22188, 22189};

    private static final int GUARDS_TO_SLAY = 16;

    private static final List<Integer> DOORS_TO_THE_BALCONY = List.of(19160014, 19160015);
    private static final int RIGHT_ALTAR_DOOR = 19160016;
    private static final int LEFT_ALTAR_DOOR = 19160017;
    private static final List<Integer> DOORS_TO_THE_ALTAR = List.of(RIGHT_ALTAR_DOOR, LEFT_ALTAR_DOOR);

    private static final Location OFFERING_PLACE = new Location(-16384, -53197, -10439, 15992);
    private static final Location CAMERA_PLACE = new Location(-16362, -53754, -10439);
    private static final List<Location> GATEKEEPER_PLACES = List.of(
            new Location(-17248, -54832, -10424, 16384),
            new Location(-15547, -54835, -10424, 16384),
            new Location(-18116, -54831, -10579, 16384),
            new Location(-14645, -54836, -10577, 16384));

    /** Below the floor of the altar, where somebody has led him towards the balcony. */
    private static final int TOO_LOW = -10500;

    private static final Location FROM_BELOW = new Location(-16393, -53433, -10439);
    private static final Location FROM_THE_RIGHT_DOOR = new Location(-15690, -54030, -10439);
    private static final Location FROM_THE_LEFT_DOOR = new Location(-17150, -54064, -10439);
    private static final int TOO_NEAR_A_DOOR = 200;

    private static final int TOWARDS_THE_OFFERING = 16384;
    private static final SkillHolder CURSE_OF_THE_RITUAL = new SkillHolder(1168, 7);

    private static final Duration UNTIL_THE_NEXT_LOOK = Duration.ofMinutes(1);
    private static final Duration PATIENCE = Duration.ofHours(5);
    private static final Duration UNTIL_THE_CURSE = Duration.ofSeconds(3);
    private static final Duration CAMERA_STAYS = Duration.ofSeconds(30);

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;

    private final ScriptState<Raid> raids = ScriptState.of(Raid.class, Raid::new);

    private static final class Raid {
        /** No ritual yet: the guards count. */
        private boolean quiet = true;

        private int guardsSlain;
        /** A blow at him or the begin of the ritual; until then the moment he appeared. */
        private long lastSignOfLife = ClockBridge.gameMillis();

        /** The handles of those the ritual has brought. */
        private final List<Integer> brought = new ArrayList<>();
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ANDREAS).spawn(this::appeared).attack(this::struck).kill(this::slain);
        on.npc(GUARDS).kill(_ -> guardSlain());
    }

    private void appeared(Npc andreas) {
        // Five hours without a blow count from here.
        raids.of(andreas);
        shutTheAltar();
        timers.with(andreas).every(UNTIL_THE_NEXT_LOOK, () -> look(andreas));
    }

    private static void shutTheAltar() {
        DOORS_TO_THE_BALCONY.forEach(door -> Doors.open(Doors.get(door)));
        DOORS_TO_THE_ALTAR.forEach(door -> Doors.close(Doors.get(door)));
    }

    private void look(Npc andreas) {
        final Raid raid = raids.of(andreas);
        if (andreas.isDead()
                || andreas.isAttackingNow()
                || ((ClockBridge.gameMillis() - raid.lastSignOfLife) < PATIENCE.toMillis())) {
            return;
        }
        raid.quiet = true;
        raid.guardsSlain = 0;
        raid.lastSignOfLife = ClockBridge.gameMillis();
        clearAway(raid);
        shutTheAltar();
        ai.giveUp(andreas);
    }

    private void clearAway(Raid raid) {
        for (int handle : raid.brought) {
            if ((World.findObject(handle) instanceof Npc npc) && KINDS_OF_THE_RITUAL.contains(npc.getId())) {
                sendAway(npc);
            }
        }
        raid.brought.clear();
    }

    /** A body stays as long as any other. */
    private void sendAway(Npc npc) {
        if (!npc.isDead()) {
            spawns.despawn(npc);
        }
    }

    private void slain(Kill kill) {
        clearAway(raids.of(kill.npc()));
        shutTheAltar();
    }

    private void struck(Attack hit) {
        final Npc andreas = hit.npc();
        if (andreas.isDead()) {
            return;
        }
        raids.of(andreas).lastSignOfLife = ClockBridge.gameMillis();
        if (andreas.getZ() <= TOO_LOW) {
            movements.teleport(andreas, FROM_BELOW);
        } else if (isNear(andreas, RIGHT_ALTAR_DOOR)) {
            movements.teleport(andreas, FROM_THE_RIGHT_DOOR);
        } else if (isNear(andreas, LEFT_ALTAR_DOOR)) {
            movements.teleport(andreas, FROM_THE_LEFT_DOOR);
        }
    }

    private static boolean isNear(Npc andreas, int door) {
        return andreas.calculateDistance2D(Doors.get(door)) <= TOO_NEAR_A_DOOR;
    }

    private void guardSlain() {
        final Npc andreas = spawns.find(ANDREAS);
        if ((andreas == null) || andreas.isDead()) {
            return;
        }
        final Raid raid = raids.of(andreas);
        if (raid.quiet && (++raid.guardsSlain == GUARDS_TO_SLAY)) {
            raid.quiet = false;
            raid.lastSignOfLife = ClockBridge.gameMillis();
            beginRitual(andreas, raid);
        }
    }

    private void beginRitual(Npc andreas, Raid raid) {
        DOORS_TO_THE_BALCONY.forEach(door -> Doors.close(Doors.get(door)));
        DOORS_TO_THE_ALTAR.forEach(door -> Doors.open(Doors.get(door)));
        GATEKEEPER_PLACES.forEach(place -> bring(raid, ALTAR_GATEKEEPER, place));
        final Npc offering = bring(raid, RITUAL_OFFERING, OFFERING_PLACE);
        timers.with(andreas).after(UNTIL_THE_CURSE, () -> curse(andreas, raid, offering));
    }

    private Npc bring(Raid raid, int npcId, Location place) {
        final Npc brought = spawns.spawn(npcId, place);
        raid.brought.add(brought.getObjectId());
        return brought;
    }

    private void curse(Npc andreas, Raid raid, Npc offering) {
        if (andreas.isDead()) {
            return;
        }
        movements.turn(andreas, TOWARDS_THE_OFFERING);
        final Npc camera = bring(raid, CAMERA, CAMERA_PLACE);
        timers.with(camera).after(CAMERA_STAYS, () -> spawns.despawn(camera));
        casting.cast(andreas, offering, CURSE_OF_THE_RITUAL);
        movements.immobilize(andreas);
        Replication.emit(andreas, SoundPlayedAt.effectFrom(andreas, andreas.getLocation(), "BS04_A"));
        show(andreas, CameraMoved.of(camera, 1500, 88, 89, 0, 5000));
        film(andreas, offering, camera);
    }

    private void film(Npc andreas, Npc offering, Npc camera) {
        final TimerScope film = timers.with(andreas, camera);
        film.after(Duration.ofMillis(300), () -> {
            if (!offering.isDead()) {
                Replication.emit(offering, GestureShown.of(offering, 1));
                Health.setHp(offering, 0);
            }
            show(andreas, CameraMoved.of(camera, 1500, 88, 89, 0, 5000));
        });
        film.after(Duration.ofMillis(600), () -> {
            sendAway(offering);
            show(andreas, CameraMoved.of(camera, 450, 88, 3, 5500, 5000));
        });
        film.after(Duration.ofSeconds(10), () -> show(andreas, CameraMoved.of(camera, 500, 88, 4, 5000, 5000)));
        film.after(Duration.ofSeconds(15), () -> show(andreas, CameraMoved.of(camera, 3000, 88, 4, 6000, 5000)));
        film.after(Duration.ofSeconds(21), () -> {
            movements.letGo(andreas);
            spawns.despawn(camera);
        });
    }

    private static void show(Npc andreas, CameraMoved picture) {
        Replication.emit(andreas, picture.inWidescreen());
    }
}
