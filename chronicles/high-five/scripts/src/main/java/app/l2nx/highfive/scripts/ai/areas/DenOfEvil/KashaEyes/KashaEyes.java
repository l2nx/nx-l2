/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.ai.areas.DenOfEvil.KashaEyes;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * The Eyes of Kasha in the Den of Evil. Four stand in each room and curse the players there, the harder the more eyes are of one kind;
 * four of a kind explode unless one of them is killed in time.
 */
@RequiredArgsConstructor
public final class KashaEyes implements Script {
    /** Invisible and immortal, one in the middle of each room: the room is remembered on it. */
    private static final int MIDDLE = 32656;

    private static final int CORNERS = 4;
    private static final int STRANGE = 2;
    private static final int STRONG = 3;
    private static final SkillHolder BETRAYAL = new SkillHolder(6149, 1);
    // Retail not confirmed.
    private static final Duration RETURN = Duration.ofSeconds(15);
    private static final Duration COUNTDOWN = Duration.ofMinutes(2);

    private static final List<Den> DENS = List.of(
            new Den(
                    200_111,
                    List.of(
                            new Location(74_312, -117_583, -2_272, 15_280),
                            new Location(73_758, -116_945, -2_216, 0),
                            new Location(74_944, -116_858, -2_220, 30_892),
                            new Location(74_475, -116_260, -2_216, 47_456))),
            new Den(
                    200_112,
                    List.of(
                            new Location(62_983, -107_259, -2_384, 12_552),
                            new Location(63_848, -106_771, -2_384, 32_784),
                            new Location(62_372, -106_514, -2_384, 0),
                            new Location(62_905, -106_109, -2_384, 51_288))),
            new Den(
                    200_113,
                    List.of(
                            new Location(68_280, -108_129, -1_160, 17_992),
                            new Location(67_062, -107_125, -1_144, 64_008),
                            new Location(68_893, -106_954, -1_160, 36_704),
                            new Location(67_838, -106_143, -1_160, 51_232))),
            new Den(
                    200_114,
                    List.of(
                            new Location(62_261, -118_263, -3_072, 12_888),
                            new Location(63_276, -117_409, -3_064, 24_760),
                            new Location(61_715, -116_623, -3_064, 59_888),
                            new Location(62_459, -116_370, -3_064, 48_624))),
            new Den(
                    200_115,
                    List.of(
                            new Location(68_104, -117_192, -2_168, 15_888),
                            new Location(69_140, -116_464, -2_168, 28_952),
                            new Location(67_311, -116_374, -2_152, 1_280),
                            new Location(68_333, -115_015, -2_168, 45_136))),
            new Den(
                    200_116,
                    List.of(
                            new Location(69_608, -119_855, -2_534, 17_251),
                            new Location(71_014, -119_027, -2_520, 31_904),
                            new Location(68_944, -118_964, -2_527, 59_874),
                            new Location(70_300, -117_942, -2_528, 46_208))),
            new Den(
                    200_117,
                    List.of(
                            new Location(67_283, -123_237, -2_912, 12_376),
                            new Location(68_383, -122_754, -2_912, 27_904),
                            new Location(66_736, -122_007, -2_896, 60_576),
                            new Location(67_894, -121_491, -2_912, 43_872))),
            new Den(
                    200_118,
                    List.of(
                            new Location(74_137, -122_733, -3_024, 13_272),
                            new Location(73_289, -121_769, -3_024, 1_024),
                            new Location(75_530, -121_477, -3_008, 34_424),
                            new Location(74_117, -120_459, -3_024, 52_344))),
            new Den(
                    200_119,
                    List.of(
                            new Location(70_972, -126_429, -3_016, 19_208),
                            new Location(69_916, -125_838, -3_024, 2_840),
                            new Location(71_658, -125_459, -3_016, 35_136),
                            new Location(70_605, -124_646, -3_040, 52_104))),
            new Den(
                    200_120,
                    List.of(
                            new Location(76_147, -128_372, -3_144, 16_152),
                            new Location(75_211, -127_441, -3_152, 0),
                            new Location(77_005, -127_406, -3_144, 32_784),
                            new Location(75_965, -126_486, -3_144, 49_120))),
            new Den(
                    200_121,
                    List.of(
                            new Location(71_544, -129_400, -3_360, 16_472),
                            new Location(70_954, -128_854, -3_360, 16),
                            new Location(72_145, -128_847, -3_368, 32_832),
                            new Location(71_573, -128_309, -3_360, 49_152))));

    private static final ScriptState<Room> ROOMS = ScriptState.of(Room.class, Room::new);
    private static final ScriptState<Place> PLACES = ScriptState.of(Place.class, Place::new);

    private final Spawns spawns;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Timers timers;

    @RequiredArgsConstructor
    private enum Kind {
        /** Attack speed. */
        CURSE(18812, 6150),
        /** Physical attack. */
        YEARNING(18813, 6152),
        /** Critical rate. */
        DESPAIR(18814, 6154);

        private final int npcId;
        private final int skillId;
    }

    /** @param zone curses who is inside */
    private record Den(int zone, List<Location> corners) {
        EffectZone area() {
            return ZoneManager.getInstance().getZoneById(zone, EffectZone.class);
        }
    }

    private record Eye(int handle, Kind kind) {}

    /** What happens in one room. */
    private static final class Room {
        /** {@code null} in a corner whose eye is dead. */
        private final Eye[] eyes = new Eye[CORNERS];

        /** {@code null} while not all eyes are of one kind. */
        private TimerScope countdown;

        int countOf(Kind kind) {
            return (int) Arrays.stream(eyes)
                    .filter(eye -> (eye != null) && (eye.kind() == kind))
                    .count();
        }

        void stopCountdown() {
            if (countdown != null) {
                countdown.cancelAll();
                countdown = null;
            }
        }
    }

    /** Where an eye stands. */
    private static final class Place {
        private int middle;
        private int corner;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MIDDLE).spawn(this::fill);
        on.npc(Arrays.stream(Kind.values()).mapToInt(kind -> kind.npcId).toArray())
                .died(this::eyeDied);
    }

    private void fill(Npc middle) {
        for (int corner = 0; corner < CORNERS; corner++) {
            open(middle, corner);
        }
    }

    private void open(Npc middle, int corner) {
        final Den den = denOf(middle);
        final Room room = ROOMS.of(middle);
        final Kind kind = Kind.values()[ClockBridge.random().nextInt(Kind.values().length)];
        final Npc eye = spawns.spawn(kind.npcId, den.corners().get(corner));
        ai.pause(eye);
        final Place place = PLACES.of(eye);
        place.middle = middle.getObjectId();
        place.corner = corner;
        room.eyes[corner] = new Eye(eye.getObjectId(), kind);
        curse(den, room, kind);
        warn(middle, den, room, kind);
    }

    private void warn(Npc middle, Den den, Room room, Kind kind) {
        switch (room.countOf(kind)) {
            case STRANGE -> tell(den, MessageKey.THE_KASHA_S_EYE_GIVES_YOU_A_STRANGE_FEELING);
            case STRONG ->
                tell(
                        den,
                        MessageKey
                                .I_CAN_FEEL_THAT_THE_ENERGY_BEING_FLOWN_IN_THE_KASHA_S_EYE_IS_GETTING_STRONGER_RAPIDLY);
            case CORNERS -> {
                tell(den, MessageKey.KASHA_S_EYE_PITCHES_AND_TOSSES_LIKE_IT_S_ABOUT_TO_EXPLODE);
                room.countdown = timers.with(middle);
                room.countdown.after(COUNTDOWN, () -> explode(middle));
            }
            default -> {
                // A single eye is not announced.
            }
        }
    }

    private void eyeDied(Npc dead) {
        final Place place = PLACES.of(dead);
        if (!(World.findObject(place.middle) instanceof Npc middle)) {
            return;
        }

        final Room room = ROOMS.of(middle);
        final Eye eye = room.eyes[place.corner];
        // The explosion has taken it out already.
        if ((eye == null) || (eye.handle() != dead.getObjectId())) {
            return;
        }

        room.stopCountdown();
        room.eyes[place.corner] = null;
        curse(denOf(middle), room, eye.kind());
        comeBack(middle, place.corner);
    }

    /** The orcs of the room die with the eyes, and nobody is rewarded for them. */
    private void explode(Npc middle) {
        final Den den = denOf(middle);
        final Room room = ROOMS.of(middle);
        final Set<Npc> dying = new LinkedHashSet<>();
        Arrays.stream(room.eyes)
                .filter(Objects::nonNull)
                .map(eye -> World.findObject(eye.handle()))
                .filter(Npc.class::isInstance)
                .map(Npc.class::cast)
                .forEach(dying::add);
        final List<Creature> betrayed = new ArrayList<>();
        for (Creature creature : den.area().getCharactersInside()) {
            if (creature.isPlayable()) {
                betrayed.add(creature);
            } else if ((creature instanceof Npc npc) && npc.isMonster() && (npc.getId() != MIDDLE)) {
                dying.add(npc);
            }
        }

        room.stopCountdown();
        Arrays.fill(room.eyes, null);
        for (Kind kind : Kind.values()) {
            curse(den, room, kind);
        }
        casting.strikeEach(betrayed, BETRAYAL);
        death.killEach(dying);
        for (int corner = 0; corner < CORNERS; corner++) {
            comeBack(middle, corner);
        }
    }

    private void comeBack(Npc middle, int corner) {
        timers.with(middle).after(RETURN, () -> open(middle, corner));
    }

    private static void curse(Den den, Room room, Kind kind) {
        den.area().addSkill(kind.skillId, room.countOf(kind));
    }

    private static void tell(Den den, MessageKey key) {
        den.area().tell(MessageShown.of(key));
    }

    private static Den denOf(Npc middle) {
        return DENS.stream()
                .filter(den -> den.area().isInsideZone(middle))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("The NPC " + MIDDLE + " stands in no room: " + middle));
    }
}
