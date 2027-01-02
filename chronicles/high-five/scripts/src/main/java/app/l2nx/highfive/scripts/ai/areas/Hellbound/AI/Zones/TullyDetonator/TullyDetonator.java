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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TullyDetonator;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * What Tully leaves behind when he dies: a detonator that his golems hasten or hold up, five machines with a medal each, his ghost that
 * knows the way to the upper floors, and the tombstone that lets a party with all medals out of the citadel.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class TullyDetonator implements Script {
    private static final int TULLY = 25544;
    private static final int CONTRAPTION = 32371;
    private static final int GOLEM = 22392;
    private static final int GHOST = 32370;
    private static final int TOMBSTONE = 32344;
    private static final List<Integer> MEDALS = List.of(10427, 10428, 10429, 10430, 10431);

    private static final Location ROOM_OF_TULLY = new Location(-12557, 273901, -9000);
    private static final int IN_HIS_ROOM = 1_000;
    private static final int[] DOORS_OF_HIS_ROOM = {19260051, 19260052};
    private static final int DAMAGE_ZONE = 200011;
    private static final Duration DAMAGE_LASTS = Duration.ofMinutes(5);

    private static final Location SIXTH_FLOOR = new Location(-12176, 279696, -13596);
    private static final Location OUT_OF_THE_CITADEL = new Location(26612, 248567, -2856);

    private static final Location GHOST_THAT_HIDES = new Location(-11984, 272928, -9040, 23644);
    private static final Duration UNTIL_IT_IS_LOST = Duration.ofMinutes(15);
    private static final Location GHOST_OF_TULLY = new Location(-14643, 274588, -9040, 49152);
    /** Another ghost, whose story the script of that tower goes on with. */
    private static final Location GHOST_OF_THE_TOWER_OF_NAIA = new Location(-45531, 245872, -14192);

    private static final int AT_ITS_PLACE = 100;

    /** In the order of their medals. The first one tells the time. */
    private static final List<Location> PLACES_OF_THE_CONTRAPTIONS = List.of(
            new Location(-12524, 273932, -9014, 49151),
            new Location(-10831, 273890, -9040, 81895),
            new Location(-10817, 273986, -9040, -16452),
            new Location(-13773, 275119, -9040, 8428),
            new Location(-11547, 271772, -9040, -19124));

    private static final List<Location> PLACES_OF_THE_GOLEMS = List.of(
            new Location(-10832, 273808, -9040, 0),
            new Location(-10816, 274096, -9040, 14964),
            new Location(-13824, 275072, -9040, -24644),
            new Location(-11504, 271952, -9040, 9328),
            new Location(-11680, 275353, -9040, 0),
            new Location(-12388, 271668, -9040, 0));
    private static final Location PLACE_OF_THE_TOMBSTONE = new Location(-14756, 274788, -9040, -13868);
    private static final Set<Integer> GO_WITH_THE_BLAST = Set.of(CONTRAPTION, GOLEM);

    private static final int SECONDS_AT_FIRST = 600;
    private static final int SECONDS_OF_A_TICK = 10;
    private static final Duration UNTIL_THE_FIRST_TICK = Duration.ofMinutes(1);
    private static final int SECONDS_OF_A_RIFT = 180;
    private static final int LEAST_SECONDS_AFTER_AN_ERROR = 60;
    private static final int MOST_SECONDS_TO_GAIN_MORE = 420;
    private static final Duration OUT_OF_ORDER = Duration.ofMinutes(1);

    private static final int NEAR_THE_TOMBSTONE = 300;
    private static final int TAKEN_BY_THE_TOMBSTONE = 6_000;
    private static final int NEAR_THE_GHOST = 3_000;

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final Speech speech;
    private final Items items;
    private final Parties parties;

    private final Life world = Lives.begin();
    private final ScriptState<Detonator> detonators = ScriptState.of(Detonator.class, Detonator::new);
    private final ScriptState<Contraption> contraptions = ScriptState.of(Contraption.class, Contraption::new);

    private static final class Detonator {
        /** {@code null} while none runs. */
        private TimerScope countdown;

        private int secondsLeft;
        /** Everybody Tully has left behind, the speaker first; some may be gone. */
        private final List<Left> left = new ArrayList<>();
    }

    /** @param handle names something else some time after the NPC is gone */
    private record Left(int handle, int npcId) {}

    private static final class Contraption {
        private boolean works;
        private boolean outOfOrder;
        /** {@code null} for one that Tully has not left. */
        private Integer medal;

        private boolean medalIsGone;
    }

    @Override
    public void register(ScriptRegistration on) {
        // No raid boss is in the world yet: Tully clears them away when he appears.
        on.whenLoaded(this::leaveTheWay);
        on.npc(TULLY)
                .spawn(tully -> {
                    if (tully.isInsideRadius3D(ROOM_OF_TULLY, IN_HIS_ROOM)) {
                        clearAway(_ -> true);
                    }
                })
                .kill(kill -> {
                    if (kill.npc().isInsideRadius2D(ROOM_OF_TULLY, IN_HIS_ROOM)) {
                        leaveEverythingBehind();
                    }
                });
        on.npc(GOLEM).kill(kill -> changeTheTime(kill.npc()));
        on.npc(CONTRAPTION)
                .firstTalk(this::showContraption)
                .link("touch_device", this::touch)
                .link("take_reward", this::takeTheMedal);
        on.npc(GHOST)
                .firstTalk(this::meetTheGhost)
                .pages(
                        "32370-01a.htm",
                        "32370-01b.htm",
                        "32370-01c.htm",
                        "32370-01d.htm",
                        "32370-01e.htm",
                        "32370-02a.htm",
                        "32370-02b.htm",
                        "32370-02c.htm")
                .link("teleport", this::leadUp);
        on.npc(TOMBSTONE)
                .firstTalk(talk -> talk.open(holdsAMedal(talk.player()) ? "32344-01.htm" : "32344-01a.htm"))
                .talk(this::leadOut);
        MEDALS.forEach(on::requireItem);
    }

    private Npc leave(int npcId, Location place) {
        final Npc npc = spawns.spawn(npcId, place);
        detonators.of(world).left.add(new Left(npc.getObjectId(), npcId));
        return npc;
    }

    private void leaveTheWay() {
        leave(GHOST, GHOST_OF_TULLY);
        leave(TOMBSTONE, PLACE_OF_THE_TOMBSTONE);
    }

    private void leaveContraption(int number) {
        contraptions.of(leave(CONTRAPTION, PLACES_OF_THE_CONTRAPTIONS.get(number))).medal = MEDALS.get(number);
    }

    /** The speaker at once, the others in turns. */
    private void leaveEverythingBehind() {
        leaveContraption(0);
        final TimerScope turns = timers.with(world);
        IntStream.range(1, PLACES_OF_THE_CONTRAPTIONS.size())
                .forEach(number -> turns.inTurn(() -> leaveContraption(number)));
        PLACES_OF_THE_GOLEMS.forEach(place -> turns.inTurn(() -> leave(GOLEM, place)));
        turns.inTurn(() -> {
            final Npc hiding = leave(GHOST, GHOST_THAT_HIDES);
            timers.with(hiding).after(UNTIL_IT_IS_LOST, () -> spawns.despawn(hiding));
        });
        turns.inTurn(this::leaveTheWay);
        for (int door : DOORS_OF_HIS_ROOM) {
            Doors.open(Doors.get(door));
        }
        start();
    }

    private void start() {
        final Detonator detonator = detonators.of(world);
        detonator.secondsLeft = SECONDS_AT_FIRST;
        detonator.countdown = timers.with(world);
        detonator.countdown.every(UNTIL_THE_FIRST_TICK, Duration.ofSeconds(SECONDS_OF_A_TICK), () -> tick(detonator));
        shout(
                NpcStringId.DETONATOR_INITIALIZATION_TIME_SET_FOR_S1_MINUTE_S_FROM_NOW,
                String.valueOf(SECONDS_AT_FIRST / 60));
    }

    private void tick(Detonator detonator) {
        detonator.secondsLeft -= SECONDS_OF_A_TICK;
        if (detonator.secondsLeft <= 0) {
            explode(detonator);
        } else if (detonator.secondsLeft <= 60) {
            shout(NpcStringId.S1_SECOND_S_REMAINING, String.valueOf(detonator.secondsLeft));
        } else if ((detonator.secondsLeft % 60) == 0) {
            shout(NpcStringId.S1_MINUTE_S_ARE_REMAINING, String.valueOf(detonator.secondsLeft / 60));
        }
    }

    private void explode(Detonator detonator) {
        detonator.countdown.cancelAll();
        detonator.countdown = null;
        clearAway(left -> GO_WITH_THE_BLAST.contains(left.npcId()));
        setDamage(true);
        timers.with(world).after(DAMAGE_LASTS, () -> setDamage(false));
    }

    private static void setDamage(boolean on) {
        ZoneManager.getInstance().getZoneById(DAMAGE_ZONE).setEnabled(on);
    }

    private void clearAway(Predicate<Left> which) {
        final List<Left> left = detonators.of(world).left;
        final TimerScope turns = timers.with(world);
        left.stream().filter(which).map(TullyDetonator::find).forEach(npc -> {
            if (npc != null) {
                turns.inTurn(() -> spawns.despawn(npc));
            }
        });
        left.removeIf(which);
    }

    /** @return {@code null} when it is gone */
    private static Npc find(Left left) {
        return (World.findObject(left.handle()) instanceof Npc npc) && (npc.getId() == left.npcId()) ? npc : null;
    }

    private void shout(NpcStringId line, String... values) {
        final List<Left> left = detonators.of(world).left;
        final Npc speaker = left.isEmpty() ? null : find(left.getFirst());
        if ((speaker != null) && (speaker.getId() == CONTRAPTION)) {
            speech.shout(speaker, line, values);
        }
    }

    private void changeTheTime(Npc golem) {
        final Detonator detonator = detonators.of(world);
        if (detonator.countdown == null) {
            return;
        }
        if (ClockBridge.random().nextInt(1_000) >= 700) {
            speech.say(golem, NpcStringId.A_FATAL_ERROR_HAS_OCCURRED);
            if (detonator.secondsLeft > SECONDS_OF_A_RIFT) {
                detonator.secondsLeft =
                        Math.max(detonator.secondsLeft - SECONDS_OF_A_RIFT, LEAST_SECONDS_AFTER_AN_ERROR);
                shout(NpcStringId.ZZZZ_CITY_INTERFERENCE_ERROR_FORWARD_EFFECT_CREATED);
            }
        } else {
            speech.say(golem, NpcStringId.TIME_RIFT_DEVICE_ACTIVATION_SUCCESSFUL);
            if (detonator.secondsLeft <= MOST_SECONDS_TO_GAIN_MORE) {
                detonator.secondsLeft += SECONDS_OF_A_RIFT;
                shout(NpcStringId.ZZZZ_CITY_INTERFERENCE_ERROR_RECURRENCE_EFFECT_CREATED);
            }
        }
    }

    private static boolean isMaestro(Player player) {
        return player.getPlayerClass().equalsOrChildOf(PlayerClass.MAESTRO);
    }

    private void showContraption(Talk talk) {
        final Contraption contraption = contraptions.of(talk.npc());
        if (contraption.works) {
            talk.open("32371-02.htm");
        } else if (contraption.outOfOrder) {
            talk.open("32371-04.htm");
        } else {
            talk.open(isMaestro(talk.player()) ? "32371-01a.htm" : "32371-01.htm");
        }
    }

    private void touch(Click click) {
        final Contraption contraption = contraptions.of(click.npc());
        if (contraption.outOfOrder) {
            click.open("32371-04.htm");
            return;
        }
        final boolean isMaestro = isMaestro(click.player());
        final int chance = (isMaestro ? 500 : 200) + (contraption.works ? 100 : 0);
        if (ClockBridge.random().nextInt(1_000) < chance) {
            contraption.works = true;
            click.open(isMaestro ? "32371-03a.htm" : "32371-03.htm");
        } else {
            putOutOfOrder(click.npc(), contraption);
            click.open("32371-04.htm");
        }
    }

    private void putOutOfOrder(Npc npc, Contraption contraption) {
        contraption.outOfOrder = true;
        timers.with(npc).after(OUT_OF_ORDER, () -> {
            contraption.outOfOrder = false;
            speech.shout(npc, NpcStringId.DE_ACTIVATE_THE_ALARM);
        });
    }

    private void takeTheMedal(Click click) {
        final Contraption contraption = contraptions.of(click.npc());
        if (!contraption.works) {
            click.open("32371-04.htm");
        } else if (holdsAMedal(click.player()) || contraption.medalIsGone) {
            click.open("32371-05.htm");
        } else if (contraption.medal != null) {
            items.give(click.player(), contraption.medal, 1);
            contraption.medalIsGone = true;
            if (!contraption.medal.equals(MEDALS.getFirst())) {
                spawns.despawn(click.npc());
            }
        }
    }

    private boolean holdsAMedal(Player player) {
        return MEDALS.stream().anyMatch(medal -> items.has(player, medal));
    }

    private void meetTheGhost(Talk talk) {
        final Npc ghost = talk.npc();
        if (ghost.isInsideRadius3D(GHOST_THAT_HIDES, AT_ITS_PLACE)) {
            speech.say(
                    ghost,
                    NpcStringId
                            .HA_HA_YOU_WERE_SO_AFRAID_OF_DEATH_LET_ME_SEE_IF_YOU_FIND_ME_IN_TIME_MAYBE_YOU_CAN_FIND_A_WAY);
            spawns.despawn(ghost);
        } else if (ghost.isInsideRadius3D(GHOST_OF_TULLY, AT_ITS_PLACE)) {
            talk.open("32370-01.htm");
        } else if (ghost.isInsideRadius3D(GHOST_OF_THE_TOWER_OF_NAIA, AT_ITS_PLACE)) {
            talk.open("32370-03.htm");
        } else {
            talk.open("32370-02.htm");
        }
    }

    private void leadUp(Click click) {
        final Player player = click.player();
        if (player.getParty() == null) {
            movements.teleport(player, SIXTH_FLOOR);
            return;
        }
        if (!parties.leadsParty(player)) {
            player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return;
        }
        final List<Player> party = parties.partyOf(player);
        if (party.stream().allMatch(member -> LocationUtil.checkIfInRange(NEAR_THE_GHOST, member, click.npc(), true))) {
            party.forEach(member -> movements.teleportNear(member, SIXTH_FLOOR));
        } else {
            click.open("32370-01f.htm");
        }
    }

    private void leadOut(Talk talk) {
        final Npc tombstone = talk.npc();
        final List<Player> party = talk.player().getParty() == null ? List.of() : parties.partyOf(talk.player());
        final List<Player> near = party.stream()
                .filter(member -> LocationUtil.checkIfInRange(NEAR_THE_TOMBSTONE, member, tombstone, true))
                .toList();
        final Map<Integer, Player> holders = new HashMap<>();
        if (near.stream().noneMatch(this::holdsAMedal)) {
            talk.open("32344-03.htm");
        } else if (!findHolders(MEDALS, near, holders)) {
            talk.open("32344-02.htm");
        } else {
            holders.forEach((medal, holder) -> items.take(holder, medal, 1));
            party.stream()
                    .filter(member -> LocationUtil.checkIfInRange(TAKEN_BY_THE_TOMBSTONE, member, tombstone, false))
                    .forEach(member -> movements.teleport(member, OUT_OF_THE_CITADEL));
        }
    }

    /** Each groove takes its medal from another member, as the tombstone says; who holds several kinds can stand for any of them. */
    private boolean findHolders(List<Integer> grooves, List<Player> members, Map<Integer, Player> holders) {
        if (grooves.isEmpty()) {
            return true;
        }

        final int medal = grooves.getFirst();
        for (Player member : members) {
            if (!holders.containsValue(member) && items.has(member, medal)) {
                holders.put(medal, member);
                if (findHolders(grooves.subList(1, grooves.size()), members, holders)) {
                    return true;
                }
                holders.remove(medal);
            }
        }
        return false;
    }
}
