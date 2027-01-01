/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.CoreNaia;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.SavedDates;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * The core under the Tower of Naia. The death of the Mutated Elpy fills it with poison and spores. Who slays enough spores of one
 * element makes the others gather and become Epidos.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class CoreNaia implements Script {
    private static final int MUTATED_ELPY = 25604;
    private static final int BASIC_SPORE = 25613;
    private static final int FIRST_SPORES = 10;
    private static final Location PLACE_OF_THE_ELPY = new Location(-45474, 247450, -13994, 49152);
    private static final Location PLACE_OF_THE_FIRST_SPORES = new Location(-45464, 246768, -14210, 49152);
    private static final List<Location> SPORES_MOVE_POINTS = List.of(
            new Location(-46080, 246368, -14183),
            new Location(-44816, 246368, -14183),
            new Location(-44224, 247440, -14184),
            new Location(-44896, 248464, -14183),
            new Location(-46064, 248544, -14183),
            new Location(-46720, 247424, -14183));

    private static final int DOOR = 18250025;
    private static final int POISON = 200100;
    private static final int PILLAR = 200101;

    /** In seconds. */
    private static final int SHORTEST_ABSENCE = 43_200;

    private static final int LONGEST_ABSENCE = 216_000;

    /** Stored under the name of the tower, whose script kept it before. */
    private static final ServerValue COMES_AT = ServerValue.named("TowerOfNaia", "elpyComesAt");

    private static final Duration A_SPORE_LIVES = Duration.ofSeconds(60);
    private static final int MOST_VANISHED = 600;
    private static final Duration UNTIL_IT_ENDS_UNBEATEN = Duration.ofSeconds(60);

    private static final int POINTS_OF_A_KILL = 2;
    private static final int POINTS_FOR_EPIDOS = 120;
    private static final int POINTS_BETWEEN_TWO_LINES = 20;
    private static final List<NpcStringId> LINES =
            List.of(NpcStringId.IT_S_S1, NpcStringId.S1_IS_STRONG, NpcStringId.IT_S_ALWAYS_S1, NpcStringId.S1_WON_T_DO);

    private static final Duration BETWEEN_TWO_LOOKS = Duration.ofSeconds(3);
    private static final int ARRIVED_FOR_EPIDOS = 10;

    private final SavedDates dates;
    private final Movements movements;
    private final NpcAi ai;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final Life world = Lives.begin();
    private final ScriptState<Challenge> challenges = ScriptState.of(Challenge.class, Challenge::new);

    private enum Scale {
        FIRE_AND_WATER,
        WIND_AND_EARTH
    }

    @RequiredArgsConstructor
    private enum Element {
        FIRE(25605, Scale.FIRE_AND_WATER, 1, "Fire", 25610, new Location(-45488, 246768, -14183)),
        WATER(25606, Scale.FIRE_AND_WATER, -1, "Water", 25609, new Location(-44767, 247419, -14183)),
        WIND(25607, Scale.WIND_AND_EARTH, 1, "Wind", 25612, new Location(-46207, 247417, -14183)),
        EARTH(25608, Scale.WIND_AND_EARTH, -1, "Earth", 25611, new Location(-45462, 248174, -14183));

        private final int sporeId;
        private final Scale scale;
        /** Where its kills move the scale: 1 up, -1 down. */
        private final int direction;

        private final String title;
        /** Comes when enough spores of this element were slain, and is of the opposite one. */
        private final int epidosId;

        private final Location gathering;

        Element opposite() {
            return switch (this) {
                case FIRE -> WATER;
                case WATER -> FIRE;
                case WIND -> EARTH;
                case EARTH -> WIND;
            };
        }
    }

    private enum Phase {
        QUIET,
        RUNNING,
        GATHERING,
        GIVEN_UP
    }

    private static final class Challenge {
        private Phase phase = Phase.QUIET;
        private final int[] scales = new int[Scale.values().length];
        /** By themselves, less those that were slain; of those who gather, how many have arrived. */
        private int vanished;

        private final Set<Integer> spores = new LinkedHashSet<>();

        /** @return the points of the scale of this element */
        int slain(Element element) {
            vanished--;
            for (Scale scale : Scale.values()) {
                if (scale == element.scale) {
                    scales[scale.ordinal()] += element.direction * POINTS_OF_A_KILL;
                } else {
                    scales[scale.ordinal()] -= Integer.signum(scales[scale.ordinal()]);
                }
            }
            return scales[element.scale.ordinal()];
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(this::begin);
        on.npc(MUTATED_ELPY).spawn(_ -> openTheCore()).kill(_ -> startTheChallenge());
        on.npc(BASIC_SPORE).spawn(spore -> sendAway(spore, this::bringTwo)).kill(kill -> slainBasic(kill.npc()));
        for (Element element : Element.values()) {
            on.npc(element.sporeId)
                    .spawn(spore -> sendAway(spore, () -> vanished(element)))
                    .kill(kill -> slain(kill.npc(), element));
        }
    }

    private Challenge challenge() {
        return challenges.of(world);
    }

    private void begin() {
        endTheChallenge();
        if (!dates.resume(COMES_AT, this::bringTheElpy)) {
            bringTheElpy();
        }
    }

    private void bringTheElpy() {
        spawns.spawn(MUTATED_ELPY, PLACE_OF_THE_ELPY);
    }

    private void openTheCore() {
        Doors.open(Doors.get(DOOR));
        zone(POISON).setEnabled(false);
        zone(PILLAR).setEnabled(false);
    }

    private void startTheChallenge() {
        challenge().phase = Phase.RUNNING;
        final int absence = ClockBridge.random().nextInt(SHORTEST_ABSENCE, LONGEST_ABSENCE + 1);
        dates.runAt(COMES_AT, Instant.ofEpochMilli(ClockBridge.wallMillis()).plusSeconds(absence), this::bringTheElpy);
        Doors.close(Doors.get(DOOR));
        zone(POISON).setEnabled(true);
        for (int i = 0; i < FIRST_SPORES; i++) {
            bring(BASIC_SPORE, PLACE_OF_THE_FIRST_SPORES);
        }
    }

    private static ZoneType zone(int zoneId) {
        return ZoneManager.getInstance().getZoneById(zoneId);
    }

    /** Kept at once: the script hears of the spawn a pass later, when the challenge may be over. */
    private void bring(int sporeId, Location place) {
        challenge().spores.add(spawns.spawn(sporeId, place).getObjectId());
    }

    private void bring(Element element) {
        bring(element.sporeId, PLACE_OF_THE_ELPY);
    }

    private void bringAny() {
        bring(Element.values()[ClockBridge.random().nextInt(Element.values().length)]);
    }

    private void bringTwo() {
        bringAny();
        bringAny();
    }

    /** @param next what comes of it when nobody slays the spore in time */
    private void sendAway(Npc spore, Runnable next) {
        if (challenge().phase != Phase.RUNNING) {
            return;
        }
        movements.walk(spore);
        goTo(spore, SPORES_MOVE_POINTS.get(ClockBridge.random().nextInt(SPORES_MOVE_POINTS.size())));
        timers.with(spore).after(A_SPORE_LIVES, () -> {
            if (!spore.isDead() && (challenge().phase == Phase.RUNNING)) {
                challenge().spores.remove(spore.getObjectId());
                next.run();
                spawns.despawn(spore);
            }
        });
    }

    private void goTo(Npc spore, Location place) {
        spawns.moveSpawnPoint(spore, place);
        movements.moveTo(spore, place);
    }

    private void vanished(Element element) {
        final Challenge challenge = challenge();
        challenge.vanished++;
        if (challenge.vanished < MOST_VANISHED) {
            bring(element.opposite());
        } else {
            challenge.phase = Phase.GIVEN_UP;
            timers.with(world).after(UNTIL_IT_ENDS_UNBEATEN, () -> {
                if (challenge.phase == Phase.GIVEN_UP) {
                    removeTheSpores();
                    endTheChallenge();
                }
            });
        }
    }

    private void slainBasic(Npc spore) {
        if (challenge().phase == Phase.RUNNING) {
            challenge().spores.remove(spore.getObjectId());
            bringTwo();
        }
    }

    private void slain(Npc spore, Element element) {
        final Challenge challenge = challenge();
        if ((challenge.phase != Phase.RUNNING) && (challenge.phase != Phase.GATHERING)) {
            return;
        }
        challenge.spores.remove(spore.getObjectId());
        if (challenge.phase == Phase.GATHERING) {
            return;
        }

        final int points = challenge.slain(element);
        if (Math.abs(points) >= POINTS_FOR_EPIDOS) {
            gather(element);
            return;
        }
        if ((points != 0)
                && ((points % POINTS_BETWEEN_TWO_LINES) == 0)
                && (ClockBridge.random().nextInt(100) < 50)) {
            speak(element);
        }
        final boolean leans = element.direction > 0 ? points > 0 : points <= 0;
        if (leans && (ClockBridge.random().nextInt(1000) > 200)) {
            bring(element.opposite());
        } else {
            bringAny();
        }
    }

    private void speak(Element element) {
        for (Npc spore : livingSpores()) {
            if (spore.getId() == element.sporeId) {
                speech.say(spore, LINES.get(ClockBridge.random().nextInt(LINES.size())), element.title);
            }
        }
    }

    private void gather(Element slain) {
        challenge().phase = Phase.GATHERING;
        challenge().vanished = 0;
        for (Npc spore : livingSpores()) {
            movements.walk(spore);
            ai.pause(spore);
            ai.letWander(spore, false);
            goTo(spore, slain.gathering);
        }
        lookLater(slain);
    }

    private void lookLater(Element slain) {
        timers.with(world).after(BETWEEN_TWO_LOOKS, () -> {
            if (challenge().phase == Phase.GATHERING) {
                look(slain);
            }
        });
    }

    private void look(Element slain) {
        final Challenge challenge = challenge();
        final List<Npc> onTheirWay = livingSpores();
        if ((challenge.vanished >= ARRIVED_FOR_EPIDOS) || onTheirWay.isEmpty()) {
            removeTheSpores();
            spawns.spawn(slain.epidosId, slain.gathering);
            endTheChallenge();
            return;
        }
        for (Npc spore : onTheirWay) {
            if (movements.isAtHome(spore)) {
                challenge.spores.remove(spore.getObjectId());
                spawns.despawn(spore);
                challenge.vanished++;
            }
        }
        lookLater(slain);
    }

    private void removeTheSpores() {
        livingSpores().forEach(spawns::despawn);
        challenge().spores.clear();
    }

    /** A handle may belong to somebody else once its spore is gone. */
    private List<Npc> livingSpores() {
        return challenge().spores.stream()
                .map(World::findObject)
                .filter(Npc.class::isInstance)
                .map(Npc.class::cast)
                .filter(npc -> !npc.isDead() && isSpore(npc.getId()))
                .toList();
    }

    private static boolean isSpore(int npcId) {
        return (npcId == BASIC_SPORE) || Arrays.stream(Element.values()).anyMatch(one -> one.sporeId == npcId);
    }

    private void endTheChallenge() {
        final Challenge challenge = challenge();
        challenge.phase = Phase.QUIET;
        challenge.vanished = 0;
        Arrays.fill(challenge.scales, 0);
        zone(POISON).setEnabled(false);
        zone(PILLAR).setEnabled(true);
    }
}
