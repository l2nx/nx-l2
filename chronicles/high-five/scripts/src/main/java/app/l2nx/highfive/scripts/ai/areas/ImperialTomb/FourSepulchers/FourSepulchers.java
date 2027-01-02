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
package app.l2nx.highfive.scripts.ai.areas.ImperialTomb.FourSepulchers;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ai.areas.ImperialTomb.FourSepulchers.SepulcherRooms.Monster;
import app.l2nx.highfive.scripts.quests.Q00620_FourGoblets.Q00620_FourGoblets;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * In the last five minutes of an hour a party may enter one of the four tombs of the Imperial Tomb. It has 50 minutes for the rooms of the
 * tomb, its shadow of Halisha and the treasure chests behind it.
 *
 * @author Mobius
 */
@RequiredArgsConstructor
public final class FourSepulchers implements Script {
    private static final int MYSTERIOUS_BOX = 31468;
    private static final int KEY_BOX = 31467;
    private static final int GHOST_OF_WIGOTH = 31452;
    private static final Set<Integer> LEFT_BY_A_RUN = Set.of(MYSTERIOUS_BOX, KEY_BOX, GHOST_OF_WIGOTH);
    private static final int[] OTHERS_WITH_A_PAGE = {GHOST_OF_WIGOTH, 31453, 31454, 31919, 31920};
    private static final int VICTIM = 18150;
    private static final int STATUE_GUARD = 18232;
    private static final int TREASURE_CHEST = 18256;
    /** In the third room it comes in place of the victim. */
    private static final int AFTER_THE_VICTIM = 18158;
    /** Their kill brings the key: in the first room, in the third, in the fourth and in the sixth. */
    private static final int[] HOLDERS_OF_A_KEY = {18120, AFTER_THE_VICTIM, 18177, 18212};

    private static final int ENTRANCE_PASS = 7075;
    private static final int USED_PASS = 7261;
    private static final int CHAPEL_KEY = 7260;
    private static final int ANTIQUE_BROOCH = 7262;
    private static final int ADENA = 57;

    private static final int FIRST_ROOM = 1;
    private static final int ROOM_OF_THE_CHARMS = 4;
    private static final int ROOM_OF_THE_STATUES = 5;
    private static final int ROOM_OF_THE_SHADOW = 7;
    private static final int TREASURY = 8;
    /** The way on opens when everybody there is dead. */
    private static final int ROOM_THAT_MAY_FILL_AGAIN = 2;

    private static final Set<Integer> ROOMS_TO_CLEAR = Set.of(ROOM_THAT_MAY_FILL_AGAIN, ROOM_OF_THE_STATUES);
    private static final List<Integer> ROOMS_BEHIND_A_GATE = List.of(2, 3, 4, 5, ROOM_OF_THE_SHADOW);

    private static final int MEMBERS_NEEDED = 4;
    private static final int TOO_HEAVY = 3;
    private static final EntryRule NEAR_THE_LEADER = EntryRule.near(700);
    private static final int SPREAD_IN_THE_HALL = 80;
    private static final int MINUTE_OF_THE_CALL = 55;
    private static final Duration A_RUN_LASTS = Duration.ofMinutes(50);
    private static final Duration GATE_STAYS_OPEN = Duration.ofSeconds(15);
    private static final Duration BETWEEN_TWO_LOOKS = Duration.ofSeconds(5);

    private static final SkillHolder PETRIFICATION = new SkillHolder(4616, 1);
    private static final Duration STATUE_IS_STONE = Duration.ofMinutes(5);

    private static final Duration UNTIL_THE_FIRST_CRY = Duration.ofSeconds(1);
    private static final Duration BETWEEN_TWO_CRIES = Duration.ofSeconds(3);
    private static final int WAY_OF_THE_VICTIM = 400;
    private static final int TOO_FAR_TO_RUN_ON = 600;
    private static final List<NpcStringId> CRIES =
            List.of(NpcStringId.HELP_ME, NpcStringId.DON_T_MISS, NpcStringId.KEEP_PUSHING);

    /** In the order of the effect zones of a tomb. */
    private static final List<Charm> CHARMS = List.of(
            new Charm(18196, NpcStringId.THE_P_ATK_REDUCTION_DEVICE_HAS_NOW_BEEN_DESTROYED),
            new Charm(18197, NpcStringId.THE_DEFENSE_REDUCTION_DEVICE_HAS_BEEN_DESTROYED),
            new Charm(18198, NpcStringId.THE_POISON_DEVICE_HAS_NOW_BEEN_DESTROYED),
            new Charm(18199, null));

    private static final MessageShown HEALING_IS_NO_LONGER_WEAKENED = MessageShown.builder(
                    MessageKey.THE_EFFECT_OF_S1_HAS_BEEN_REMOVED)
            .skill(4624, 9)
            .build();

    private static final List<Tomb> TOMBS = List.of(
            // The Conquerors.
            Tomb.builder()
                    .number(1)
                    .statue(31921)
                    .zone(200221)
                    .firstHall(new Location(181632, -85587, -7218))
                    .firstGatekeeper(31925)
                    .firstGate(25150012)
                    .shadow(25346)
                    .firstEffect(200122)
                    .boxes(List.of(
                            new Location(182074, -85579, -7216, 32768),
                            new Location(183868, -85577, -7216, 32768),
                            new Location(185681, -85573, -7216, 32768),
                            new Location(187498, -85566, -7216, 32768),
                            new Location(189306, -85571, -7216, 32768)))
                    .build(),
            // The Emperors.
            Tomb.builder()
                    .number(2)
                    .statue(31922)
                    .zone(200222)
                    .firstHall(new Location(179963, -88978, -7218))
                    .firstGatekeeper(31930)
                    .firstGate(25150002)
                    .shadow(25342)
                    .firstEffect(200126)
                    .boxes(List.of(
                            new Location(180375, -88968, -7216, 32768),
                            new Location(182151, -88962, -7216, 32768),
                            new Location(183960, -88964, -7216, 32768),
                            new Location(185792, -88966, -7216, 32768),
                            new Location(187625, -88953, -7216, 32768)))
                    .build(),
            // The Great Sages.
            Tomb.builder()
                    .number(3)
                    .statue(31923)
                    .zone(200224)
                    .firstHall(new Location(173217, -86132, -7218))
                    .firstGatekeeper(31935)
                    .firstGate(25150032)
                    .shadow(25339)
                    .firstEffect(200130)
                    .boxes(List.of(
                            new Location(173218, -85703, -7216, 49152),
                            new Location(173206, -83929, -7216, 49152),
                            new Location(173208, -82085, -7216, 49152),
                            new Location(173191, -80290, -7216, 49152),
                            new Location(173198, -78465, -7216, 49152)))
                    .build(),
            // The Judges.
            Tomb.builder()
                    .number(4)
                    .statue(31924)
                    .zone(200223)
                    .firstHall(new Location(175608, -82296, -7218))
                    .firstGatekeeper(31940)
                    .firstGate(25150022)
                    .shadow(25349)
                    .firstEffect(200134)
                    .boxes(List.of(
                            new Location(175601, -81905, -7216, 49152),
                            new Location(175619, -80094, -7216, 49152),
                            new Location(175608, -78268, -7216, 49152),
                            new Location(175588, -76472, -7216, 49152),
                            new Location(175594, -74655, -7216, 49152)))
                    .build());

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Speech speech;
    private final Drops drops;
    private final Items items;
    private final Quests quests;
    private final Parties parties;

    private final SepulcherRooms rooms = new SepulcherRooms();
    private final Life world = Lives.begin();
    private final ScriptState<Runs> runs = ScriptState.of(Runs.class, Runs::new);

    /** @param line {@code null} for the one against healing: what the client has for it says that the device is yet to come */
    private record Charm(int npcId, NpcStringId line) {}

    /**
     * @param number of the tomb in the file of the rooms
     * @param firstGatekeeper the five have numbers in a row, as the gates and the effect zones
     * @param boxes the places of the Mysterious Box of the rooms 1 to 5
     */
    @Builder(toBuilder = true)
    private record Tomb(
            int number,
            int statue,
            int zone,
            Location firstHall,
            int firstGatekeeper,
            int firstGate,
            int shadow,
            int firstEffect,
            List<Location> boxes) {
        int[] gatekeepers() {
            return inARow(firstGatekeeper, ROOMS_BEHIND_A_GATE.size());
        }

        int[] gates() {
            return inARow(firstGate, ROOMS_BEHIND_A_GATE.size());
        }

        int[] effects() {
            return inARow(firstEffect, CHARMS.size());
        }

        private static int[] inARow(int first, int number) {
            return IntStream.range(first, first + number).toArray();
        }
    }

    private static final class Runs {
        /** By the number of the tomb. */
        private final Map<Integer, Run> byTomb = new HashMap<>();
    }

    /** What a party does in a tomb from its entry to that of the next one. */
    @RequiredArgsConstructor
    private static final class Run {
        /** Ends with the run. */
        private final TimerScope course;

        /** Of the entry. */
        private long hour;
        /** The handles of those who were led in. */
        private final List<Integer> party = new ArrayList<>();

        private int room = FIRST_ROOM;
        private final Set<Integer> usedGatekeepers = new HashSet<>();
        /** Those who have to fall before the way on opens. */
        private final List<Standing> standing = new ArrayList<>();
        /** Where the last of them was seen last: its body may be gone before the next look. */
        private Location placeOfTheLast;
    }

    /** @param handle names something else some time after the monster is gone */
    private record Standing(int handle, int npcId) {}

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(this::awaitTheCall);

        for (Tomb tomb : TOMBS) {
            showItsPage(on, tomb.statue());
            on.npc(tomb.statue()).link("ENTER", click -> enter(click, tomb));
            for (int gatekeeper : tomb.gatekeepers()) {
                showItsPage(on, gatekeeper);
            }
            on.npc(tomb.gatekeepers()).link("OPEN_GATE", click -> openGate(click, tomb));
            on.npc(tomb.shadow()).spawn(this::stayThere).kill(kill -> openTheTreasury(kill.npc(), tomb));
        }
        for (int npcId : OTHERS_WITH_A_PAGE) {
            showItsPage(on, npcId);
        }
        on.npc(MYSTERIOUS_BOX).firstTalk(this::openTheBox);
        on.npc(KEY_BOX).firstTalk(this::takeTheKey);

        on.npc(HOLDERS_OF_A_KEY).kill(kill -> leaveTheKey(kill.npc().getLocation()));
        on.npc(VICTIM)
                .spawn(this::frighten)
                .kill(kill -> spawns.spawn(AFTER_THE_VICTIM, kill.npc().getLocation()));
        for (Charm charm : CHARMS) {
            on.npc(charm.npcId()).spawn(this::stayThere).kill(kill -> endItsEffect(kill, charm));
        }
        on.npc(STATUE_GUARD).spawn(this::turnToStone);
        on.npc(TREASURE_CHEST).spawn(this::stayThere).kill(this::dropAdena);
    }

    private static void showItsPage(ScriptRegistration on, int npcId) {
        on.npc(npcId).firstTalk(npcId + ".html");
    }

    private void awaitTheCall() {
        final ZonedDateTime now = ZonedDateTime.now(ClockBridge.wallClock());
        final ZonedDateTime inThisHour = now.truncatedTo(ChronoUnit.HOURS).withMinute(MINUTE_OF_THE_CALL);
        final ZonedDateTime next = now.isBefore(inThisHour) ? inThisHour : inThisHour.plusHours(1);
        timers.with(world).after(Duration.between(now, next), this::callThePlayers);
    }

    private void callThePlayers() {
        for (Tomb tomb : TOMBS) {
            final Npc statue = spawns.find(tomb.statue());
            if (statue != null) {
                speech.shout(statue, NpcStringId.YOU_MAY_NOW_ENTER_THE_SEPULCHER);
                speech.shout(
                        statue,
                        NpcStringId
                                .IF_YOU_PLACE_YOUR_HAND_ON_THE_STONE_STATUE_IN_FRONT_OF_EACH_SEPULCHER_YOU_WILL_BE_ABLE_TO_ENTER);
            }
        }
        awaitTheCall();
    }

    private void enter(Click click, Tomb tomb) {
        final Player leader = click.player();
        final QuestProgress goblets = quests.of(leader, Q00620_FourGoblets.class);
        if (!goblets.isInTheLog()) {
            click.openNothingHere();
            return;
        }
        if (!goblets.isStarted()) {
            return;
        }
        final String refusal = refusalOf(leader, tomb);
        if (refusal != null) {
            click.open(tomb.statue() + refusal);
        } else if (areReady(click, tomb)) {
            begin(tomb, leader);
            click.open(tomb.statue() + "-OK.html");
        }
    }

    private boolean isAtTheQuest(Player player) {
        return quests.of(player, Q00620_FourGoblets.class).isStarted();
    }

    /** @return the end of the name of its page, {@code null} when the group may come */
    private String refusalOf(Player leader, Tomb tomb) {
        final Party party = leader.getParty();
        if (party == null) {
            return "-SP.html";
        }
        if (!party.isLeader(leader)) {
            return "-NL.html";
        }
        if (zone(tomb.zone()).hasPlayersInside() || isAwaitingItsParty(tomb)) {
            return "-FULL.html";
        }
        if (minuteOfTheHour() < MINUTE_OF_THE_CALL) {
            return "-NE.html";
        }
        return parties.partyOf(leader).size() < MEMBERS_NEEDED ? "-SP.html" : null;
    }

    /** In the hour of its entry: who still loads the first hall is in no zone yet. */
    private boolean isAwaitingItsParty(Tomb tomb) {
        final Run run = runOf(tomb);
        return (run.hour == hour())
                && run.party.stream()
                        .map(World::getPlayer)
                        .anyMatch(member -> (member != null)
                                && member.isTeleporting()
                                && zone(tomb.zone()).isInsideZone(member));
    }

    /** Counted from the epoch. */
    private static long hour() {
        return ClockBridge.wallMillis() / Duration.ofHours(1).toMillis();
    }

    /** Of the server, as the statues call by it: not every time zone is whole hours away from UTC. */
    private static int minuteOfTheHour() {
        return ZonedDateTime.now(ClockBridge.wallClock()).getMinute();
    }

    private boolean areReady(Click click, Tomb tomb) {
        final Player leader = click.player();
        for (Player member : parties.partyOf(leader)) {
            final ViewEvent tooFar = NEAR_THE_LEADER.refusalOf(leader, member);
            if (tooFar != null) {
                leader.tell(tooFar);
                return false;
            }
            final QuestProgress goblets = quests.of(member, Q00620_FourGoblets.class);
            if (!goblets.isStarted() && !goblets.isCompleted()) {
                click.open(tomb.statue() + "-NS.html", Map.of("member", member.getName()));
                return false;
            }
            if (!items.has(member, ENTRANCE_PASS)) {
                click.open(tomb.statue() + "-SE.html", Map.of("member", member.getName()));
                return false;
            }
            if (member.getWeightPenalty() >= TOO_HEAVY) {
                member.tell(MessageKey.INVENTORY_NEARLY_FULL);
                return false;
            }
        }
        return true;
    }

    private void begin(Tomb tomb, Player leader) {
        runOf(tomb).course.cancelAll();
        final Run run = new Run(timers.with(world));
        run.hour = hour();
        runs.of(world).byTomb.put(tomb.number(), run);
        clear(tomb, run);
        parties.partyOf(leader).forEach(member -> {
            run.party.add(member.getObjectId());
            lead(member, tomb);
        });
        run.course.after(Duration.ofMinutes(60L - minuteOfTheHour()), () -> bringTheBox(tomb, run));
        timers.with(world).after(A_RUN_LASTS, () -> zone(tomb.zone()).oustAllPlayers());
    }

    private Run runOf(Tomb tomb) {
        return runs.of(world).byTomb.computeIfAbsent(tomb.number(), _ -> new Run(timers.with(world)));
    }

    private void clear(Tomb tomb, Run run) {
        zone(tomb.zone()).getCharactersInside().forEach(creature -> {
            if ((creature instanceof Npc npc) && (npc.isMonster() || LEFT_BY_A_RUN.contains(npc.getId()))) {
                run.course.inTurn(() -> spawns.despawn(npc));
            }
        });
        setEffects(tomb, false);
        for (int gate : tomb.gates()) {
            Doors.close(Doors.get(gate));
        }
    }

    private static void setEffects(Tomb tomb, boolean on) {
        for (int effect : tomb.effects()) {
            zone(effect).setEnabled(on);
        }
    }

    private static ZoneType zone(int id) {
        return ZoneManager.getInstance().getZoneById(id);
    }

    private void lead(Player member, Tomb tomb) {
        movements.teleportNear(member, tomb.firstHall(), SPREAD_IN_THE_HALL);
        items.take(member, ENTRANCE_PASS, 1);
        items.takeAll(member, CHAPEL_KEY);
        if (!items.has(member, ANTIQUE_BROOCH)) {
            items.give(member, USED_PASS, 1);
        }
    }

    /** Only the rooms 1 to 5 have one. */
    private void bringTheBox(Tomb tomb, Run run) {
        if (run.room <= tomb.boxes().size()) {
            spawns.spawn(MYSTERIOUS_BOX, tomb.boxes().get(run.room - 1));
        }
    }

    private void openTheBox(Talk talk) {
        final Npc box = talk.npc();
        // Gone it is in no zone any more.
        final Optional<Tomb> here = TOMBS.stream()
                .filter(tomb -> zone(tomb.zone()).isCharacterInZone(box))
                .findFirst();
        spawns.despawn(box);
        here.ifPresent(tomb -> fill(tomb, runOf(tomb)));
    }

    /** One by one: the large rooms are too many for one pass of the world. */
    private void fill(Tomb tomb, Run run) {
        final boolean hasToBeCleared = ROOMS_TO_CLEAR.contains(run.room);
        run.standing.clear();
        for (Monster monster : rooms.of(tomb.number(), run.room)) {
            run.course.inTurn(() -> {
                final Npc npc = spawns.spawn(monster.npcId(), monster.place());
                if (hasToBeCleared) {
                    run.standing.add(new Standing(npc.getObjectId(), monster.npcId()));
                }
            });
        }
        if (run.room == ROOM_OF_THE_CHARMS) {
            setEffects(tomb, true);
        }
        if (hasToBeCleared) {
            lookLater(tomb, run);
        }
    }

    /** Behind those who have still to come. */
    private void lookLater(Tomb tomb, Run run) {
        run.course.after(BETWEEN_TWO_LOOKS, () -> run.course.inTurn(() -> look(tomb, run)));
    }

    private void look(Tomb tomb, Run run) {
        run.standing.removeIf(standing -> {
            final Npc npc = find(standing);
            if (npc != null) {
                run.placeOfTheLast = npc.getLocation();
            }
            return (npc == null) || npc.isDead();
        });
        if (!run.standing.isEmpty()) {
            lookLater(tomb, run);
        } else if (run.room == ROOM_OF_THE_STATUES) {
            run.room++;
            fill(tomb, run);
        } else if (run.room == ROOM_THAT_MAY_FILL_AGAIN) {
            if (ClockBridge.random().nextBoolean()) {
                fill(tomb, run);
            } else {
                leaveTheKey(run.placeOfTheLast);
            }
        }
    }

    /** @return {@code null} when it is gone */
    private static Npc find(Standing standing) {
        return (World.findObject(standing.handle()) instanceof Npc npc) && (npc.getId() == standing.npcId())
                ? npc
                : null;
    }

    private void leaveTheKey(Location place) {
        spawns.spawn(KEY_BOX, place);
    }

    private void takeTheKey(Talk talk) {
        spawns.despawn(talk.npc());
        items.give(talk.player(), CHAPEL_KEY, 1);
    }

    private void openGate(Click click, Tomb tomb) {
        final Player player = click.player();
        final Npc gatekeeper = click.npc();
        final Run run = runOf(tomb);
        if (!isAtTheQuest(player) || run.usedGatekeepers.contains(gatekeeper.getId())) {
            click.openNothingHere();
            return;
        }
        if (!items.has(player, CHAPEL_KEY)) {
            click.open("Gatekeeper-no.html", Map.of("npcname", gatekeeper.getName()));
            return;
        }

        items.takeAll(player, CHAPEL_KEY);
        run.usedGatekeepers.add(gatekeeper.getId());
        run.room++;
        if (ROOMS_BEHIND_A_GATE.contains(run.room)) {
            final int gate = tomb.gates()[ROOMS_BEHIND_A_GATE.indexOf(run.room)];
            Doors.open(Doors.get(gate));
            run.course.after(GATE_STAYS_OPEN, () -> Doors.close(Doors.get(gate)));
        }
        if (run.room < ROOM_OF_THE_SHADOW) {
            bringTheBox(tomb, run);
        } else {
            fill(tomb, run);
        }
        speech.say(gatekeeper, NpcStringId.THE_MONSTERS_HAVE_SPAWNED);
    }

    private void openTheTreasury(Npc shadow, Tomb tomb) {
        final Run run = runOf(tomb);
        run.room = TREASURY;
        fill(tomb, run);
        spawns.spawnNear(GHOST_OF_WIGOTH, shadow.getLocation());
    }

    private void stayThere(Npc npc) {
        ai.letWander(npc, false);
    }

    private void frighten(Npc victim) {
        stayThere(victim);
        ai.pause(victim);
        movements.run(victim);
        timers.with(victim).every(UNTIL_THE_FIRST_CRY, BETWEEN_TWO_CRIES, () -> {
            if (!victim.isDead()) {
                runAbout(victim);
            }
        });
    }

    private void runAbout(Npc victim) {
        final RandomGenerator random = ClockBridge.random();
        final Location home = victim.getSpawn();
        final int x = home.getX() + random.nextInt(-WAY_OF_THE_VICTIM, WAY_OF_THE_VICTIM + 1);
        final int y = home.getY() + random.nextInt(-WAY_OF_THE_VICTIM, WAY_OF_THE_VICTIM + 1);
        if (victim.calculateDistance2D(home) < TOO_FAR_TO_RUN_ON) {
            movements.moveTo(victim, movements.reachable(victim, x, y));
        }
        speech.say(victim, CRIES.get(random.nextInt(CRIES.size())));
    }

    private void endItsEffect(Kill kill, Charm charm) {
        final int number = CHARMS.indexOf(charm);
        final Optional<ZoneType> ended = TOMBS.stream()
                .map(tomb -> zone(tomb.firstEffect() + number))
                .filter(effect -> effect.isInsideZone(kill.player()))
                .findFirst();
        ended.ifPresent(effect -> effect.setEnabled(false));
        if (charm.line() != null) {
            speech.say(kill.npc(), charm.line());
        } else {
            ended.ifPresent(
                    effect -> effect.getPlayersInside().forEach(player -> player.tell(HEALING_IS_NO_LONGER_WEAKENED)));
        }
    }

    private void turnToStone(Npc statue) {
        stayThere(statue);
        casting.cast(statue, statue, PETRIFICATION);
        ai.neverReturn(statue);
        timers.with(statue).after(STATUE_IS_STONE, () -> casting.end(statue, PETRIFICATION));
    }

    private void dropAdena(Kill kill) {
        drops.drop(kill.npc(), kill.player(), ADENA, ClockBridge.random().nextInt(300, 1_301));
    }
}
