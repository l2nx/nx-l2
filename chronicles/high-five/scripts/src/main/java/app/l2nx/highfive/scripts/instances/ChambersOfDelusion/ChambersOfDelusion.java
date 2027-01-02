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
package app.l2nx.highfive.scripts.instances.ChambersOfDelusion;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Heard;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptEvent;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The Chambers of Delusion move a party from room to room: by time, or when its leader gives a manager the mark. In one room waits
 * Aenkinel, and only time leads to him: neither the entry nor the mark does, or a party would come in again and again until it stands
 * before him. In a small chamber he waits at each change by chance, in a great one at the end.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class ChambersOfDelusion implements Script {
    private static final int TEMPLATE_ID_EAST = 127;
    private static final int TEMPLATE_ID_WEST = 128;
    private static final int TEMPLATE_ID_SOUTH = 129;
    private static final int TEMPLATE_ID_NORTH = 130;
    private static final int TEMPLATE_ID_SQUARE = 131;
    private static final int TEMPLATE_ID_TOWER = 132;

    private static final List<Chamber> CHAMBERS = List.of(
            Chamber.builder()
                    .template(TEMPLATE_ID_EAST)
                    .guardian(32658)
                    .firstManager(32664)
                    .aenkinel(25690)
                    .rooms(List.of(
                            new Location(-122368, -218972, -6720),
                            new Location(-122352, -218044, -6720),
                            new Location(-122368, -220220, -6720),
                            new Location(-121440, -218444, -6720)))
                    .raidRoom(new Location(-121424, -220124, -6720))
                    .build(),
            Chamber.builder()
                    .template(TEMPLATE_ID_WEST)
                    .guardian(32659)
                    .firstManager(32669)
                    .aenkinel(25691)
                    .rooms(List.of(
                            new Location(-108960, -218892, -6720),
                            new Location(-108976, -218028, -6720),
                            new Location(-108960, -220204, -6720),
                            new Location(-108032, -218428, -6720)))
                    .raidRoom(new Location(-108032, -220140, -6720))
                    .build(),
            Chamber.builder()
                    .template(TEMPLATE_ID_SOUTH)
                    .guardian(32660)
                    .firstManager(32674)
                    .aenkinel(25692)
                    .rooms(List.of(
                            new Location(-122368, -207820, -6720),
                            new Location(-122368, -206940, -6720),
                            new Location(-122368, -209116, -6720),
                            new Location(-121456, -207356, -6720)))
                    .raidRoom(new Location(-121440, -209004, -6720))
                    .build(),
            Chamber.builder()
                    .template(TEMPLATE_ID_NORTH)
                    .guardian(32661)
                    .firstManager(32679)
                    .aenkinel(25693)
                    .rooms(List.of(
                            new Location(-108976, -207772, -6720),
                            new Location(-108976, -206972, -6720),
                            new Location(-108960, -209164, -6720),
                            new Location(-108048, -207340, -6720)))
                    .raidRoom(new Location(-108048, -209020, -6720))
                    .build(),
            Chamber.builder()
                    .template(TEMPLATE_ID_SQUARE)
                    .guardian(32662)
                    .firstManager(32684)
                    .aenkinel(25694)
                    .rooms(List.of(
                            new Location(-122368, -153388, -6688),
                            new Location(-122368, -152524, -6688),
                            new Location(-120480, -155116, -6688),
                            new Location(-120480, -154236, -6688),
                            new Location(-121440, -151212, -6688),
                            new Location(-120464, -152908, -6688),
                            new Location(-122368, -154700, -6688),
                            new Location(-121440, -152908, -6688)))
                    .raidRoom(new Location(-121440, -154572, -6688))
                    .great(true)
                    .build(),
            Chamber.builder()
                    .template(TEMPLATE_ID_TOWER)
                    .guardian(32663)
                    .firstManager(32693)
                    .aenkinel(25695)
                    .rooms(List.of(
                            new Location(-108976, -153372, -6688),
                            new Location(-108960, -152524, -6688),
                            new Location(-107088, -155052, -6688),
                            new Location(-107104, -154236, -6688),
                            new Location(-108048, -151244, -6688),
                            new Location(-107088, -152956, -6688),
                            new Location(-108992, -154604, -6688),
                            new Location(-108032, -152892, -6688)))
                    .raidRoom(new Location(-108048, -154572, -6688))
                    .great(true)
                    .build());

    private static final int DELUSION_MARK = 15311;
    private static final String NO_PARTY = "no_party.html";
    private static final String NO_LEADER = "no_leader.html";
    private static final String NO_MARK = "no_item.html";
    private static final String NO_ROOM = "no_room.html";

    private static final int LEAST_LEVEL = 80;
    private static final int NEAR_THE_LEADER = 1000;

    private static final long LEAST_WAIT_SECONDS = 480;
    private static final int MORE_WAIT_SECONDS = 120;
    private static final Duration AFTER_A_SMALL_RAID = Duration.ofMinutes(1);
    private static final Duration FROM_THE_QUAKE_TO_THE_CHANGE = Duration.ofSeconds(5);
    private static final Duration LENGTH_OF_THE_QUAKE = Duration.ofSeconds(10);
    private static final int STRENGTH_OF_THE_QUAKE = 20;
    /** In a thousand, for each change by time in a small chamber. */
    private static final int CHANCE_OF_A_SMALL_RAID = 325;
    /** With less than this left a great chamber leads to its raid. */
    private static final Duration END_OF_A_GREAT_CHAMBER = Duration.ofMinutes(10);

    private static final Duration FOR_A_GREAT_RAID = Duration.ofMinutes(20);
    private static final Duration AFTER_A_GREAT_RAID = Duration.ofMinutes(5);
    private static final Duration BETWEEN_TWO_WATCHES = Duration.ofMinutes(1);

    private static final CharacterValue RETURN_X = CharacterValue.named("ChambersOfDelusion", "returnX");
    private static final CharacterValue RETURN_Y = CharacterValue.named("ChambersOfDelusion", "returnY");
    private static final CharacterValue RETURN_Z = CharacterValue.named("ChambersOfDelusion", "returnZ");

    private static final int[] CHESTS = {18838, 18820, 18823};
    private static final int CHANCE_OF_A_LUCKY_CHEST = 25;
    private static final int AROUND_A_CHEST = 2000;
    private static final SkillHolder LUCK = new SkillHolder(5758, 1);
    private static final SkillHolder EXPLOSION = new SkillHolder(5376, 4);
    private static final List<Treasure> TREASURES = List.of(
            Treasure.builder().chance(33).itemId(4042).count(3).build(),
            Treasure.builder().chance(50).itemId(4044).count(4).build(),
            Treasure.builder().chance(50).itemId(4043).count(4).build(),
            Treasure.builder().chance(16).itemId(9628).count(2).build());

    private final Reflections reflections;
    private final Parties parties;
    private final Movements movements;
    private final Casting casting;
    private final Speech speech;
    private final Items items;
    private final Drops drops;
    private final ScriptEvents scriptEvents;
    private final Death death;
    private final ScriptState<Chest> chests = ScriptState.of(Chest.class, Chest::new);

    /**
     * @param firstManager one stands in each room, in the order of their numbers, the last before the raid
     * @param great open once a day, and the raid is its end
     */
    @Builder(toBuilder = true)
    private record Chamber(
            int template,
            int guardian,
            int firstManager,
            int aenkinel,
            List<Location> rooms,
            Location raidRoom,
            boolean great) {
        private int[] managers() {
            return IntStream.rangeClosed(firstManager, lastManager()).toArray();
        }

        private int lastManager() {
            return firstManager + rooms.size();
        }
    }

    private static final class Run {
        private Location room;

        /** {@code null} once the run is over: nobody gives orders any more. */
        private Party party;

        private TimerScope change;
        private TimerScope watch;

        private Run(Location firstRoom) {
            room = firstRoom;
        }
    }

    private static final class Chest {
        private boolean used;
    }

    private record ChestOpened(boolean lucky) implements ScriptEvent {}

    /** @param chance in a hundred */
    @Builder(toBuilder = true)
    private record Treasure(int chance, int itemId, int count) {}

    @Override
    public void register(ScriptRegistration on) {
        List.of(NO_PARTY, NO_LEADER, NO_MARK, NO_ROOM).forEach(on::requirePage);
        on.requireItem(DELUSION_MARK);
        CHAMBERS.forEach(chamber -> new Dungeon(chamber).register(on));
        on.npc(CHESTS).attack(this::strike).hears(ChestOpened.class, this::openWith);
    }

    /** All runs of one of the chambers. */
    private final class Dungeon {
        private final Chamber chamber;
        private final ReflectionScope<Run> runs;

        private Dungeon(Chamber chamber) {
            this.chamber = chamber;
            runs = reflections.of(chamber.template(), Run.class, () -> new Run(oneOf(chamber.rooms())));
        }

        private void register(ScriptRegistration on) {
            on.npc(chamber.guardian()).talk(this::enter);
            runs.npc(on, chamber.managers())
                    .link("next_room", this::takeTheMark)
                    .link("go_out", this::leadOut)
                    .link("look_party", this::leadToTheParty);
            runs.npc(on, chamber.aenkinel()).died(Reentries::lockRunOf).kill(kill -> goOnAfterTheRaid(kill.npc()));
        }

        private void enter(Talk talk) {
            final Player leader = talk.player();
            final List<Player> party = parties.partyOf(leader);
            // The entry moves the leader at once.
            final Map<Player, Location> before =
                    party.stream().collect(Collectors.toMap(Function.identity(), Location::new));
            final EntryOutcome outcome = runs.enterTogether(
                    leader,
                    party,
                    run -> run.room,
                    ChambersOfDelusion.this::mayBegin,
                    EntryRule.fromLevel(LEAST_LEVEL),
                    EntryRule.near(NEAR_THE_LEADER));
            if (outcome != EntryOutcome.NEW) {
                return;
            }

            before.forEach((member, place) -> {
                items.takeAll(member, DELUSION_MARK);
                rememberThePlace(member, place);
            });
            items.give(leader, DELUSION_MARK, 1);
            begin(leader);
        }

        private void begin(Player leader) {
            final Run run = runs.of(leader);
            run.party = leader.getParty();
            run.change = runs.timers(leader);
            run.watch = runs.timers(leader);
            final Npc manager = runs.find(leader, chamber.firstManager());
            run.watch.every(BETWEEN_TWO_WATCHES, () -> leadOutStrangers(manager));
            planTheChange(manager, drawnWait());
            runs.spawnGroupInTurn(leader.getInstanceId(), "monsters", _ -> {});
        }

        private Duration drawnWait() {
            return Duration.ofSeconds(LEAST_WAIT_SECONDS + ClockBridge.random().nextInt(MORE_WAIT_SECONDS));
        }

        /** Not when the run ends by then. */
        private void planTheChange(Npc manager, Duration wait) {
            if (runs.timeLeft(manager).compareTo(wait) <= 0) {
                return;
            }
            final TimerScope change = runs.of(manager).change;
            change.after(wait.minus(FROM_THE_QUAKE_TO_THE_CHANGE), () -> {
                quake(manager);
                change.after(FROM_THE_QUAKE_TO_THE_CHANGE, () -> changeTheRoom(manager, true));
            });
        }

        private void quake(Npc manager) {
            thoseInside(manager, runs.of(manager).party)
                    .forEach(member ->
                            member.tell(EarthquakeFelt.at(member, STRENGTH_OF_THE_QUAKE, LENGTH_OF_THE_QUAKE)));
        }

        private List<Player> thoseInside(Npc manager, Party party) {
            return runs.playersInside(manager).stream()
                    .filter(player -> player.getParty() == party)
                    .toList();
        }

        private void changeTheRoom(Npc manager, boolean byTime) {
            final Run run = runs.of(manager);
            run.room = isTimeForTheRaid(manager, byTime) ? chamber.raidRoom() : anotherRoom(run.room);
            final Location place =
                    new Location(run.room.getX(), run.room.getY(), run.room.getZ(), 0, manager.getInstanceId());
            inTurn(manager, thoseInside(manager, run.party), member -> movements.teleportNear(member, place));

            if (isInTheLastRoom(run)) {
                runs.endIn(manager, runs.timeLeft(manager).plus(FOR_A_GREAT_RAID));
                speech.say(
                        runs.find(manager, chamber.lastManager()),
                        NpcStringId.TWENTY_MINUTES_ARE_ADDED_TO_THE_REMAINING_TIME_IN_THE_INSTANT_ZONE);
            } else {
                planTheChange(manager, drawnWait());
            }
        }

        /**
         * A whole party would take too long for one pass of the world. Who has left the chamber or the game before their turn is left
         * alone.
         */
        private void inTurn(Npc manager, List<Player> players, Consumer<Player> piece) {
            final TimerScope turns = runs.timers(manager);
            players.forEach(player -> turns.inTurn(() -> {
                if (player.isOnline() && (player.getInstanceId() == manager.getInstanceId())) {
                    piece.accept(player);
                }
            }));
        }

        /** Neither time nor the mark leads on from the raid of a great chamber. */
        private boolean isInTheLastRoom(Run run) {
            return chamber.great() && (run.room == chamber.raidRoom());
        }

        private boolean isTimeForTheRaid(Npc manager, boolean byTime) {
            return chamber.great()
                    ? runs.timeLeft(manager).compareTo(END_OF_A_GREAT_CHAMBER) < 0
                    : byTime
                            && (runs.of(manager).room != chamber.raidRoom())
                            && (ClockBridge.random().nextInt(1000) < CHANCE_OF_A_SMALL_RAID);
        }

        /** Each but that of the raid is as likely as the others. */
        private Location anotherRoom(Location present) {
            return oneOf(
                    chamber.rooms().stream().filter(room -> room != present).toList());
        }

        private static Location oneOf(List<Location> rooms) {
            return rooms.get(ClockBridge.random().nextInt(rooms.size()));
        }

        private void takeTheMark(Click click) {
            if (isRefused(click)) {
                return;
            }
            final Run run = runs.of(click.npc());
            if (isInTheLastRoom(run)) {
                click.open(NO_ROOM);
                return;
            }
            if (!items.has(click.player(), DELUSION_MARK)) {
                click.open(NO_MARK);
                return;
            }
            items.takeAll(click.player(), DELUSION_MARK);
            run.change.cancelAll();
            changeTheRoom(click.npc(), false);
        }

        /** Only the leader of the party that has entered may give orders; another one reads that. */
        private boolean isRefused(Click click) {
            if (click.player().getParty() == null) {
                click.open(NO_PARTY);
                return true;
            }
            if ((click.player().getParty() != runs.of(click.npc()).party) || !parties.leadsParty(click.player())) {
                click.open(NO_LEADER);
                return true;
            }
            return false;
        }

        /** It ends the run, so nobody stays behind, whatever party they are of by now. */
        private void leadOut(Click click) {
            if (isRefused(click)) {
                return;
            }
            final Npc manager = click.npc();
            final Run run = runs.of(manager);
            run.change.cancelAll();
            run.watch.cancelAll();
            inTurn(manager, runs.playersInside(manager), player -> leadOut(manager, player));
            // Behind them: the pieces end with the run.
            runs.timers(manager).inTurn(() -> endTheRun(manager));
        }

        /** Who comes back meanwhile is put out by the end of it, and who has logged out inside finds themselves outside. */
        private void endTheRun(Npc manager) {
            runs.of(manager).party = null;
            runs.closeOnceEmpty(manager);
            runs.endIn(manager, Duration.ZERO);
        }

        private void leadOut(WorldObject inside, Player player) {
            final Location place = rememberedPlaceOf(player);
            if ((place.getX() == 0) && (place.getY() == 0)) {
                // Who has come in some other way has none.
                runs.eject(player);
            } else {
                movements.teleportNear(player, place);
            }
            runs.release(inside, player);
        }

        private void leadToTheParty(Click click) {
            final Run run = runs.of(click.npc());
            if (click.player().getParty() == run.party) {
                movements.teleport(click.player(), run.room);
            }
        }

        private void leadOutStrangers(Npc manager) {
            final Run run = runs.of(manager);
            if (runs.timeLeft(manager).compareTo(BETWEEN_TWO_WATCHES) < 0) {
                run.watch.cancelAll();
                return;
            }
            final List<Player> strangers = runs.playersInside(manager).stream()
                    .filter(player -> player.getParty() != run.party)
                    .toList();
            inTurn(manager, strangers, stranger -> leadOut(manager, stranger));
        }

        private void goOnAfterTheRaid(Npc aenkinel) {
            if (!chamber.great()) {
                runs.of(aenkinel).change.cancelAll();
                planTheChange(runs.find(aenkinel, chamber.firstManager()), AFTER_A_SMALL_RAID);
            } else if (runs.timeLeft(aenkinel).compareTo(AFTER_A_GREAT_RAID) > 0) {
                runs.endIn(aenkinel, AFTER_A_GREAT_RAID);
            }
            runs.spawnGroup(aenkinel, "boxes");
        }
    }

    /** Also a game master needs a party. */
    private boolean mayBegin(Player leader) {
        if (leader.getParty() == null) {
            leader.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            return false;
        }
        if (!parties.leadsParty(leader)) {
            leader.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }
        return true;
    }

    private static void rememberThePlace(Player player, Location place) {
        RETURN_X.set(player, place.getX());
        RETURN_Y.set(player, place.getY());
        RETURN_Z.set(player, place.getZ());
    }

    private static Location rememberedPlaceOf(Player player) {
        return new Location((int) RETURN_X.of(player), (int) RETURN_Y.of(player), (int) RETURN_Z.of(player));
    }

    private void strike(Attack blow) {
        final Npc npc = blow.npc();
        final Chest chest = chests.of(npc);
        if (chest.used || (npc.getCurrentHp() >= (npc.getMaxHp() / 10))) {
            return;
        }

        chest.used = true;
        final boolean isLucky = ClockBridge.random().nextInt(100) < CHANCE_OF_A_LUCKY_CHEST;
        if (isLucky) {
            TREASURES.stream()
                    .filter(treasure -> ClockBridge.random().nextInt(100) < treasure.chance())
                    .forEach(treasure -> drops.drop(npc, blow.player(), treasure.itemId(), treasure.count()));
        }
        scriptEvents.send(npc, AROUND_A_CHEST, new ChestOpened(isLucky));
        burst(npc, isLucky);
    }

    private void openWith(Heard<ChestOpened> other) {
        chests.of(other.npc()).used = true;
        burst(other.npc(), other.event().lucky());
    }

    private void burst(Npc chest, boolean isLucky) {
        if (isLucky) {
            casting.cast(chest, LUCK);
            death.kill(chest, null);
        } else {
            // It kills the chest by itself.
            casting.cast(chest, EXPLOSION);
        }
    }
}
