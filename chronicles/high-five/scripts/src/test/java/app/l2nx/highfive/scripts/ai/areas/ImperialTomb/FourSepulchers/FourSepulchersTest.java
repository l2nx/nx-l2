/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.ImperialTomb.FourSepulchers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.areas.ImperialTomb.FourSepulchers.SepulcherRooms.Monster;
import app.l2nx.highfive.scripts.quests.Q00620_FourGoblets.Q00620_FourGoblets;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FourSepulchersTest {
    // A loop per test: a run leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int ENTRANCE_PASS = 7075;
    private static final int USED_PASS = 7261;
    private static final int CHAPEL_KEY = 7260;
    private static final int ANTIQUE_BROOCH = 7262;
    private static final int MYSTERIOUS_BOX = 31468;
    private static final int KEY_BOX = 31467;
    private static final int GHOST = 31452;
    private static final int TREASURE_CHEST = 18256;
    private static final Duration BETWEEN_TWO_LOOKS = Duration.ofSeconds(5);

    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final Drops drops = mock(Drops.class);
    private final Quests quests = mock(Quests.class);
    private final Pockets pockets = new Pockets();
    private final SepulcherRooms rooms = new SepulcherRooms();
    private final Map<Integer, ZoneType> zones = new HashMap<>();
    private final Map<Integer, Boolean> zonesOn = new TreeMap<>();
    private final Map<Integer, Door> doors = new HashMap<>();
    private final Map<Integer, Boolean> gatesOpen = new TreeMap<>();
    private final Map<Integer, Npc> byHandle = new HashMap<>();
    private final Map<Npc, Location> standing = new LinkedHashMap<>();
    private final List<Monster> arrivals = new ArrayList<>();
    private final Deque<Boolean> coins = new ArrayDeque<>();
    private final Deque<Integer> rolls = new ArrayDeque<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private int nextHandle = 1_000;
    private MockedStatic<World> world;
    private ScriptPlay play;

    /** One of the four, as the test needs it. */
    private record Tomb(
            int number, int statue, int zone, Location hall, int gatekeeper, int gate, int shadow, int effects) {
        static final Tomb CONQUERORS =
                new Tomb(1, 31921, 200221, new Location(181632, -85587, -7218), 31925, 25150012, 25346, 200122);
        static final Tomb EMPERORS =
                new Tomb(2, 31922, 200222, new Location(179963, -88978, -7218), 31930, 25150002, 25342, 200126);
        static final Tomb SAGES =
                new Tomb(3, 31923, 200224, new Location(173217, -86132, -7218), 31935, 25150032, 25339, 200130);
        static final Tomb JUDGES =
                new Tomb(4, 31924, 200223, new Location(175608, -82296, -7218), 31940, 25150022, 25349, 200134);

        static Tomb of(int number) {
            return List.of(CONQUERORS, EMPERORS, SAGES, JUDGES).get(number - 1);
        }

        static Tomb at(Location place) {
            if (place.getX() < 178_000) {
                return place.getX() < 174_400 ? SAGES : JUDGES;
            }
            return place.getY() < -87_300 ? EMPERORS : CONQUERORS;
        }

        boolean holds(Creature creature) {
            return (creature.getLocation().getZ() < -7_000) && (at(creature.getLocation()) == this);
        }
    }

    /** Each player has a bag of their own. */
    private static final class Pockets extends Items {
        private final Map<Player, Map<Integer, Long>> bags = new HashMap<>();

        private Map<Integer, Long> of(Player player) {
            return bags.computeIfAbsent(player, _ -> new TreeMap<>());
        }

        @Override
        public boolean has(Player player, int itemId) {
            return of(player).containsKey(itemId);
        }

        @Override
        public Item give(Player player, int itemId, long count) {
            of(player).merge(itemId, count, Long::sum);
            return null;
        }

        @Override
        public boolean take(Player player, int itemId, long count) {
            of(player).computeIfPresent(itemId, (_, had) -> had > count ? had - count : null);
            return true;
        }

        @Override
        public void takeAll(Player player, int... itemIds) {
            Arrays.stream(itemIds).forEach(of(player)::remove);
        }
    }

    @BeforeEach
    void setUp() {
        bind(FixedClockBinding.bind(WorldLoopExtension.callInPass(ClockBridge::clock), () -> new Dice()));
        world = bind(mockStatic(World.class));
        world.when(() -> World.findObject(anyInt())).thenAnswer(call -> byHandle.get(call.<Integer>getArgument(0)));
        final MockedStatic<Doors> doorMoves = bind(mockStatic(Doors.class));
        doorMoves
                .when(() -> Doors.get(anyInt()))
                .thenAnswer(call -> doors.computeIfAbsent(call.getArgument(0), _ -> mock(Door.class)));
        doorMoves.when(() -> Doors.open(any())).thenAnswer(call -> gatesOpen.put(numberOf(call.getArgument(0)), true));
        doorMoves
                .when(() -> Doors.close(any()))
                .thenAnswer(call -> gatesOpen.put(numberOf(call.getArgument(0)), false));
        final ZoneManager zoneManager = mock(ZoneManager.class);
        when(zoneManager.getZoneById(anyInt())).thenAnswer(call -> zone(call.getArgument(0)));
        bind(mockStatic(ZoneManager.class)).when(ZoneManager::getInstance).thenReturn(zoneManager);

        play = bind(new ScriptPlay(new FourSepulchers(
                ScriptPlay.timers(), spawns, movements, ai, casting, speech, drops, pockets, quests, new Parties())));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> appear(call.getArgument(0), call.getArgument(1)));
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> appear(call.getArgument(0), call.getArgument(1)));
        doAnswer(call -> {
                    vanish(call.getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
    }

    private final class Dice implements RandomGenerator {
        @Override
        public long nextLong() {
            throw new AssertionError("a draw the test does not know");
        }

        @Override
        public int nextInt(int least, int bound) {
            final int roll = rolls.remove();
            assertThat(roll).isBetween(least, bound - 1);
            return roll;
        }

        @Override
        public int nextInt(int bound) {
            return nextInt(0, bound);
        }

        @Override
        public boolean nextBoolean() {
            return coins.remove();
        }
    }

    private <T extends AutoCloseable> T bind(T binding) {
        bindings.add(binding);
        return binding;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private int numberOf(Door door) {
        return doors.entrySet().stream()
                .filter(known -> known.getValue() == door)
                .findFirst()
                .orElseThrow()
                .getKey();
    }

    private ZoneType zone(int id) {
        return zones.computeIfAbsent(id, _ -> {
            final ZoneType zone = mock(ZoneType.class);
            doAnswer(call -> zonesOn.put(id, call.getArgument(0))).when(zone).setEnabled(anyBoolean());
            // Who has left the world is in no zone any more.
            when(zone.isCharacterInZone(any())).thenAnswer(call -> {
                final Npc npc = call.getArgument(0);
                final Tomb tomb = Tomb.at(npc.getLocation());
                return standing.containsKey(npc) && (tomb.zone() == id) && tomb.holds(npc);
            });
            when(zone.getCharactersInside())
                    .thenAnswer(_ -> standing.keySet().stream()
                            .filter(zone::isCharacterInZone)
                            .map(Creature.class::cast)
                            .toList());
            return zone;
        });
    }

    private Attackable npc(int npcId, Location place) {
        final Attackable npc = play.npc(npcId);
        final int handle = nextHandle++;
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getLocation()).thenReturn(place);
        when(npc.isMonster()).thenReturn(npcId < 31_000);
        byHandle.put(handle, npc);
        return npc;
    }

    private Npc appear(int npcId, Location place) {
        final Attackable npc = npc(npcId, place);
        standing.put(npc, place);
        arrivals.add(new Monster(npcId, place));
        return npc;
    }

    private void vanish(Npc npc) {
        standing.remove(npc);
        byHandle.remove(npc.getObjectId());
        Lives.end(npc);
    }

    private List<Attackable> all(Tomb tomb, int npcId) {
        return standing.keySet().stream()
                .filter(npc -> (npc.getId() == npcId) && tomb.holds(npc))
                .map(Attackable.class::cast)
                .toList();
    }

    private Attackable theOnly(Tomb tomb, int npcId) {
        final List<Attackable> found = all(tomb, npcId);
        assertThat(found).as("the NPCs " + npcId).hasSize(1);
        return found.getFirst();
    }

    private Player player() {
        final Player player = play.player();
        final int handle = nextHandle++;
        when(player.getObjectId()).thenReturn(handle);
        world.when(() -> World.getPlayer(handle)).thenReturn(player);
        quest(player, true, false);
        return player;
    }

    private void quest(Player player, boolean started, boolean completed) {
        final QuestProgress progress = mock(QuestProgress.class);
        when(progress.isStarted()).thenReturn(started);
        when(progress.isCompleted()).thenReturn(completed);
        when(quests.of(player, Q00620_FourGoblets.class)).thenReturn(progress);
        when(progress.isInTheLog()).thenReturn(started || completed);
    }

    /** Four players with what an entry asks for; the first one leads. */
    private List<Player> party() {
        return party(4);
    }

    private List<Player> party(int size) {
        final List<Player> members = new ArrayList<>();
        final Party party = mock(Party.class);
        for (int i = 0; i < size; i++) {
            final Player member = player();
            final String name = "member" + i;
            when(member.getName()).thenReturn(name);
            final PlayerAppearance appearance = mock(PlayerAppearance.class);
            when(appearance.getVisibleName()).thenReturn(name);
            when(member.getAppearance()).thenReturn(appearance);
            when(member.getParty()).thenReturn(party);
            pockets.give(member, ENTRANCE_PASS, 2);
            members.add(member);
        }
        when(party.isLeader(members.getFirst())).thenReturn(true);
        when(party.getMembers()).thenReturn(members);
        return members;
    }

    private void ask(Tomb tomb, Player player) {
        play.click(player, tomb.statue(), "ENTER");
    }

    private void waitForMinute(int minute) {
        final long now = WorldLoopExtension.callInPass(ClockBridge::wallMillis) / 60_000 % 60;
        play.pass(Duration.ofMinutes((60 + minute - now) % 60));
    }

    /** @return who leads the party that is in now */
    private Player enter(Tomb tomb) {
        waitForMinute(55);
        final Player leader = party().getFirst();
        ask(tomb, leader);
        assertThat(play.pagesOf(leader)).containsExactly(tomb.statue() + "-OK.html");
        return leader;
    }

    private void openTheBox(Tomb tomb, Player player) {
        play.firstTalk(player, theOnly(tomb, MYSTERIOUS_BOX));
    }

    private void kill(Player player, Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        play.kill(player, npc);
    }

    /** Somebody comes with a key for the gate of this number, from 0 on. */
    private void openGate(Tomb tomb, int number, Player player) {
        pockets.give(player, CHAPEL_KEY, 1);
        play.click(player, tomb.gatekeeper() + number, "OPEN_GATE");
    }

    private void takeTheKey(Tomb tomb, Player player, Location place) {
        final Attackable box = theOnly(tomb, KEY_BOX);
        assertThat(standing.get(box)).isEqualTo(place);
        play.firstTalk(player, box);
        assertThat(all(tomb, KEY_BOX)).isEmpty();
        assertThat(pockets.of(player)).containsEntry(CHAPEL_KEY, 1L);
    }

    private void assertArrived(Tomb tomb, int room) {
        assertThat(arrivals).containsExactlyElementsOf(rooms.of(tomb.number(), room));
        arrivals.clear();
    }

    @Nested
    class Entry {
        private final Tomb tomb = Tomb.CONQUERORS;

        @Test
        void statue_shouldHaveNothing_forWhoNeverHadTheQuest() {
            final Player stranger = player();
            quest(stranger, false, false);

            ask(tomb, stranger);

            assertThat(play.pagesOf(stranger)).hasSize(1).first().asString().doesNotStartWith("31921");
        }

        @Test
        void statue_shouldNotAnswer_whoIsDoneWithTheQuest() {
            final Player player = player();
            quest(player, false, true);

            ask(tomb, player);

            assertThat(play.pagesOf(player)).isEmpty();
        }

        /** The first that holds: what is right is taken away from the last condition on. */
        @Test
        void statue_shouldRefuse_inThisOrder() {
            final List<Player> members = party();
            final Player leader = members.getFirst();
            final Party party = leader.getParty();
            final List<String> pages = new ArrayList<>();
            when(party.getMembers()).thenReturn(members.subList(0, 3));
            when(party.isLeader(leader)).thenReturn(false);
            when(leader.getParty()).thenReturn(null);
            when(zone(tomb.zone()).hasPlayersInside()).thenReturn(true);

            ask(tomb, leader);
            pages.add("31921-SP.html");
            when(leader.getParty()).thenReturn(party);
            ask(tomb, leader);
            pages.add("31921-NL.html");
            when(party.isLeader(leader)).thenReturn(true);
            ask(tomb, leader);
            pages.add("31921-FULL.html");
            when(zone(tomb.zone()).hasPlayersInside()).thenReturn(false);
            play.pass(Duration.ofMinutes(55).minusMillis(1));
            ask(tomb, leader);
            pages.add("31921-NE.html");
            play.pass(Duration.ofMillis(1));
            ask(tomb, leader);
            pages.add("31921-SP.html");
            when(party.getMembers()).thenReturn(members);
            ask(tomb, leader);
            pages.add("31921-OK.html");

            assertThat(play.pagesOf(leader)).containsExactlyElementsOf(pages);
        }

        @Test
        void statue_shouldNameTheMember_whoIsNotReady() {
            play.write("31921-NS.html", "no quest %member%");
            play.write("31921-SE.html", "no pass %member%");
            waitForMinute(55);
            final List<Player> members = party();
            quest(members.get(2), false, false);
            pockets.takeAll(members.get(1), ENTRANCE_PASS);

            ask(tomb, members.getFirst());
            pockets.give(members.get(1), ENTRANCE_PASS, 1);
            ask(tomb, members.getFirst());
            quest(members.get(2), false, true);
            ask(tomb, members.getFirst());

            assertThat(play.pagesOf(members.getFirst()))
                    .containsExactly("no pass member1", "no quest member2", "31921-OK.html");
        }

        @ParameterizedTest(name = "the member {0}")
        @ValueSource(ints = {0, 3})
        void statue_shouldTellOnlyTheMember_whoseBagIsTooHeavy(int heavy) {
            waitForMinute(55);
            final List<Player> members = party();
            when(members.get(heavy).getWeightPenalty()).thenReturn(3);

            ask(tomb, members.getFirst());

            for (Player member : members) {
                verify(member, times(member == members.get(heavy) ? 1 : 0)).tell(MessageKey.INVENTORY_NEARLY_FULL);
                assertThat(play.pagesOf(member)).isEmpty();
                assertThat(pockets.of(member)).containsExactly(Map.entry(ENTRANCE_PASS, 2L));
            }
            verifyNoInteractions(movements);
        }

        /** Nobody is left behind, also of a party that has enough members without them. */
        @Test
        void leader_shouldReadWhoStandsTooFarAway_andNobodyGoesIn() {
            waitForMinute(55);
            final List<Player> members = party(5);
            when(members.getLast().getX()).thenReturn(701);

            ask(tomb, members.getFirst());

            verify(members.getFirst())
                    .tell(MessageShown.builder(
                                    MessageKey
                                            .C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED)
                            .player("member4")
                            .build());
            assertThat(play.pagesOf(members.getFirst())).isEmpty();
            members.forEach(member -> assertThat(pockets.of(member)).containsExactly(Map.entry(ENTRANCE_PASS, 2L)));
            verifyNoInteractions(movements);
        }

        /** The minutes of the server, as the statues call by them. */
        @ParameterizedTest(name = "minute {0} in UTC: {1}")
        @CsvSource({"24, 31921-NE.html", "25, 31921-OK.html", "55, 31921-NE.html"})
        void party_shouldEnterAtMinute55OfTheServer_whereverItStands(int minute, String page) {
            final ManualGameClock inIndia = new ManualGameClock(
                    WorldLoopExtension.WALL_START.plus(Duration.ofMinutes(minute)), ZoneId.of("Asia/Kolkata"));
            bind(FixedClockBinding.bind(inIndia, () -> new Dice()));
            final Player leader = party().getFirst();

            ask(tomb, leader);

            assertThat(play.pagesOf(leader)).containsExactly(page);
        }

        @ParameterizedTest(name = "tomb {0}")
        @ValueSource(ints = {1, 2, 3, 4})
        void party_shouldPayAndGoToTheFirstHall(int number) {
            final Tomb tomb = Tomb.of(number);
            waitForMinute(55);
            final List<Player> members = party(5);
            pockets.give(members.get(0), CHAPEL_KEY, 5);
            pockets.give(members.get(1), ANTIQUE_BROOCH, 1);
            when(members.get(2).getX()).thenReturn(700);
            doAnswer(_ -> when(members.getFirst().getX()).thenReturn(181_632))
                    .when(movements)
                    .teleportNear(eq(members.getFirst()), any(), anyInt());

            ask(tomb, members.getFirst());

            for (Player member : members) {
                verify(movements).teleportNear(member, tomb.hall(), 80);
            }
            assertThat(pockets.of(members.get(0))).isEqualTo(Map.of(ENTRANCE_PASS, 1L, USED_PASS, 1L));
            assertThat(pockets.of(members.get(1))).isEqualTo(Map.of(ENTRANCE_PASS, 1L, ANTIQUE_BROOCH, 1L));
            assertThat(play.pagesOf(members.getFirst())).containsExactly(tomb.statue() + "-OK.html");
            assertThat(gatesOpen)
                    .isEqualTo(Map.of(
                            tomb.gate(),
                            false,
                            tomb.gate() + 1,
                            false,
                            tomb.gate() + 2,
                            false,
                            tomb.gate() + 3,
                            false,
                            tomb.gate() + 4,
                            false));
            assertThat(zonesOn)
                    .isEqualTo(Map.of(
                            tomb.effects(),
                            false,
                            tomb.effects() + 1,
                            false,
                            tomb.effects() + 2,
                            false,
                            tomb.effects() + 3,
                            false));
        }

        @Test
        void entry_shouldClearTheTomb_inTurns() {
            final Location hall = tomb.hall();
            for (int npcId : new int[] {18132, 18256, 25346, MYSTERIOUS_BOX, KEY_BOX, GHOST}) {
                appear(npcId, hall);
            }
            final Npc gatekeeper = appear(31925, hall);
            final Npc elsewhere = appear(18132, Tomb.EMPERORS.hall());
            waitForMinute(55);
            final Player leader = party().getFirst();

            try (BusyMassWork work = new BusyMassWork()) {
                ask(tomb, leader);
                assertThat(standing).hasSize(8);
                work.end();
            }

            assertThat(standing).containsOnlyKeys(gatekeeper, elsewhere);
        }

        /** Who still loads the hall stands in it already, and no zone knows them. */
        @Test
        void tomb_shouldBeFull_whileItsPartyArrives() {
            waitForMinute(55);
            final List<Player> first = party();
            final Player last = first.getLast();
            ask(tomb, first.getFirst());
            load(last, true);
            final List<Player> next = party();
            final Player leader = next.getFirst();

            ask(tomb, leader);
            assertThat(play.pagesOf(leader)).containsExactly("31921-FULL.html");
            next.forEach(member -> assertThat(pockets.of(member)).containsExactly(Map.entry(ENTRANCE_PASS, 2L)));
            ask(Tomb.EMPERORS, leader);

            assertThat(play.pagesOf(leader)).containsExactly("31921-FULL.html", "31922-OK.html");
        }

        @Test
        void tomb_shouldBeFree_onceNobodyIsOnTheWayInAnyMore() {
            waitForMinute(55);
            final List<Player> first = party();
            ask(tomb, first.getFirst());
            // On the way to somewhere else.
            load(first.get(0), false);
            // Has left the game while loading.
            load(first.get(1), true);
            world.when(() -> World.getPlayer(first.get(1).getObjectId())).thenReturn(null);
            final Player leader = party().getFirst();

            ask(tomb, leader);

            assertThat(play.pagesOf(leader)).containsExactly("31921-OK.html");
        }

        @Test
        void tomb_shouldBeFree_inTheNextHour_thoughSomebodyStillLoads() {
            waitForMinute(59);
            final List<Player> first = party();
            ask(tomb, first.getFirst());
            load(first.getLast(), true);
            waitForMinute(55);
            final Player leader = party().getFirst();

            ask(tomb, leader);

            assertThat(play.pagesOf(leader)).containsExactly("31921-OK.html");
        }

        private void load(Player member, boolean theTomb) {
            when(member.isTeleporting()).thenReturn(true);
            when(zone(tomb.zone()).isInsideZone(member)).thenReturn(theTomb);
        }

        @ParameterizedTest(name = "minute {0}: {1} minutes")
        @CsvSource({"55, 5", "59, 1"})
        void firstBox_shouldComeInAsManyWholeMinutesAsTheHourHasLeft(int minute, int minutes) {
            waitForMinute(minute);
            play.pass(Duration.ofSeconds(30));
            ask(tomb, party().getFirst());

            play.pass(Duration.ofMinutes(minutes).minusMillis(1));
            assertThat(arrivals).isEmpty();
            play.pass(Duration.ofMillis(1));

            assertThat(arrivals)
                    .containsExactly(new Monster(MYSTERIOUS_BOX, new Location(182074, -85579, -7216, 32768)));
        }

        @Test
        void everybody_shouldBeSentOut_after50Minutes() {
            enter(tomb);

            play.pass(Duration.ofMinutes(50).minusMillis(1));
            verify(zone(tomb.zone()), never()).oustAllPlayers();
            play.pass(Duration.ofMillis(1));
            verify(zone(tomb.zone())).oustAllPlayers();
        }

        @Test
        void nextParty_shouldPlayTheTombFromItsBeginning() {
            for (int run = 0; run < 2; run++) {
                final Player leader = enter(tomb);
                play.pass(Duration.ofMinutes(5));
                openTheBox(tomb, leader);
                openGate(tomb, 0, leader);
                openTheBox(tomb, leader);
                openGate(tomb, 1, leader);
                assertThat(theOnly(tomb, MYSTERIOUS_BOX).getLocation().getX()).isEqualTo(185_681);
            }
        }

        /** Neither its box nor the look at its monsters reaches the next one. */
        @Test
        void nextRun_shouldNotFeelTheOneBefore() {
            final Player leader = enter(tomb);
            play.pass(Duration.ofMinutes(2));
            ask(tomb, leader);

            play.pass(Duration.ofMinutes(3));

            theOnly(tomb, MYSTERIOUS_BOX);
        }
    }

    @Nested
    class Rooms {
        @ParameterizedTest(name = "tomb {0}")
        @ValueSource(ints = {1, 2, 3, 4})
        void party_shouldGoFromRoomToRoom(int number) {
            final Tomb tomb = Tomb.of(number);
            final Player leader = enter(tomb);
            play.pass(Duration.ofMinutes(5));
            arrivals.clear();

            openTheBox(tomb, leader);
            assertThat(all(tomb, MYSTERIOUS_BOX)).isEmpty();
            assertArrived(tomb, 1);
            kill(leader, theOnly(tomb, 18120));
            goOn(tomb, 0, leader, rooms.of(number, 1).getFirst().place());

            assertArrived(tomb, 2);
            coins.add(false);
            all(tomb, 18141).forEach(npc -> kill(leader, npc));
            play.pass(BETWEEN_TWO_LOOKS);
            goOn(tomb, 1, leader, rooms.of(number, 2).getLast().place());

            assertArrived(tomb, 3);
            final Attackable victim = theOnly(tomb, 18150);
            kill(leader, victim);
            final Attackable rewarder = theOnly(tomb, 18158);
            assertThat(standing.get(rewarder)).isEqualTo(standing.get(victim));
            kill(leader, rewarder);
            zonesOn.clear();
            goOn(tomb, 2, leader, standing.get(victim));

            assertArrived(tomb, 4);
            assertThat(zonesOn)
                    .isEqualTo(Map.of(
                            tomb.effects(),
                            true,
                            tomb.effects() + 1,
                            true,
                            tomb.effects() + 2,
                            true,
                            tomb.effects() + 3,
                            true));
            final Attackable holder = theOnly(tomb, 18177);
            kill(leader, holder);
            goOn(tomb, 3, leader, standing.get(holder));

            assertArrived(tomb, 5);
            rooms.of(number, 5).stream()
                    .map(Monster::npcId)
                    .distinct()
                    .flatMap(npcId -> all(tomb, npcId).stream())
                    .forEach(npc -> kill(leader, npc));
            play.pass(BETWEEN_TWO_LOOKS);
            assertArrived(tomb, 6);
            kill(leader, theOnly(tomb, 18212));
            takeTheKey(tomb, leader, standing.get(theOnly(tomb, 18212)));
            arrivals.clear();
            play.click(leader, tomb.gatekeeper() + 4, "OPEN_GATE");
            assertThat(gatesOpen).containsEntry(tomb.gate() + 4, true);

            assertArrived(tomb, 7);
            final Attackable shadow = theOnly(tomb, tomb.shadow());
            kill(leader, shadow);
            verify(spawns).spawnNear(GHOST, standing.get(shadow));
            assertThat(arrivals.removeLast().npcId()).isEqualTo(GHOST);
            assertArrived(tomb, 8);
        }

        /** Takes the key, goes through the gate and opens the box behind it. */
        private void goOn(Tomb tomb, int gate, Player player, Location placeOfTheKey) {
            takeTheKey(tomb, player, placeOfTheKey);
            play.click(player, tomb.gatekeeper() + gate, "OPEN_GATE");
            assertThat(pockets.of(player)).doesNotContainKey(CHAPEL_KEY);
            assertThat(gatesOpen).containsEntry(tomb.gate() + gate, true);
            assertThat(theOnly(tomb, MYSTERIOUS_BOX).getLocation()).isEqualTo(placeOfTheBox(tomb, gate));
            arrivals.clear();
            openTheBox(tomb, player);
        }

        /** The five of a tomb stand in a row. */
        private Location placeOfTheBox(Tomb tomb, int gate) {
            final int[][] places = switch (tomb.number()) {
                case 1 -> new int[][] {{183868, -85577}, {185681, -85573}, {187498, -85566}, {189306, -85571}};
                case 2 -> new int[][] {{182151, -88962}, {183960, -88964}, {185792, -88966}, {187625, -88953}};
                case 3 -> new int[][] {{173206, -83929}, {173208, -82085}, {173191, -80290}, {173198, -78465}};
                default -> new int[][] {{175619, -80094}, {175608, -78268}, {175588, -76472}, {175594, -74655}};
            };
            return new Location(places[gate][0], places[gate][1], -7216, tomb.number() < 3 ? 32768 : 49152);
        }

        @Test
        void monsters_shouldComeInTurns() {
            final Tomb tomb = Tomb.CONQUERORS;
            final Player leader = enter(tomb);
            play.pass(Duration.ofMinutes(5));
            arrivals.clear();

            try (BusyMassWork work = new BusyMassWork()) {
                openTheBox(tomb, leader);
                assertThat(arrivals).isEmpty();
                work.end();
            }

            assertArrived(tomb, 1);
        }

        @Test
        void secondRoom_shouldFillAgain_untilTheCoinFallsForTheKey() {
            final Tomb tomb = Tomb.JUDGES;
            final Player leader = reachTheSecondRoom(tomb);

            for (boolean again : new boolean[] {true, true, false}) {
                assertArrived(tomb, 2);
                final List<Attackable> ten = all(tomb, 18141);
                assertThat(ten).hasSize(10);
                ten.subList(0, 9).forEach(npc -> kill(leader, npc));
                play.pass(BETWEEN_TWO_LOOKS);
                assertThat(arrivals).isEmpty();
                coins.add(again);
                kill(leader, ten.getLast());
                // The last one has run after somebody.
                when(ten.getLast().getLocation()).thenReturn(new Location(175_000, -80_000, -7_200));
                play.pass(BETWEEN_TWO_LOOKS.minusMillis(1));
                assertThat(arrivals).isEmpty();
                play.pass(Duration.ofMillis(1));
                WorldLoopExtension.runInPass(() -> ten.forEach(FourSepulchersTest.this::vanish));
            }

            assertThat(arrivals).containsExactly(new Monster(KEY_BOX, new Location(175_000, -80_000, -7_200)));
            play.pass(Duration.ofMinutes(1));
            assertThat(arrivals).hasSize(1);
        }

        /** A body may be gone before the next look: the place it was seen at last counts. */
        @Test
        void key_shouldLieWhereTheLastOneWasSeen_whenNobodyIsLeft() {
            final Tomb tomb = Tomb.JUDGES;
            final Player leader = reachTheSecondRoom(tomb);
            final List<Attackable> ten = all(tomb, 18141);
            final Location seen = new Location(175_001, -80_001, -7_200);
            when(ten.getLast().getLocation()).thenReturn(seen);
            play.pass(BETWEEN_TWO_LOOKS);
            arrivals.clear();
            coins.add(false);

            ten.forEach(npc -> kill(leader, npc));
            WorldLoopExtension.runInPass(() -> ten.forEach(FourSepulchersTest.this::vanish));
            play.pass(BETWEEN_TWO_LOOKS);

            assertThat(arrivals).containsExactly(new Monster(KEY_BOX, seen));
        }

        /** One comes in each turn here, and whoever comes falls at once. */
        @Test
        void look_shouldWait_forThoseWhoHaveStillToCome() {
            final Tomb tomb = Tomb.JUDGES;
            final Player leader = enter(tomb);
            play.pass(Duration.ofMinutes(5));
            openTheBox(tomb, leader);
            openGate(tomb, 0, leader);
            arrivals.clear();
            coins.add(false);
            final long[] nanos = new long[1];
            doAnswer(call -> {
                        nanos[0] += Duration.ofSeconds(1).toNanos();
                        final Npc npc = appear(call.getArgument(0), call.getArgument(1));
                        when(npc.isDead()).thenReturn(true);
                        return npc;
                    })
                    .when(spawns)
                    .spawn(eq(18141), any());
            final MassWork before = MassWork.swap(new MassWork(() -> nanos[0]));
            try {
                openTheBox(tomb, leader);
                assertThat(arrivals).hasSizeLessThan(3);
                play.pass(BETWEEN_TWO_LOOKS);
                for (int turn = 0; (turn < 100) && all(tomb, KEY_BOX).isEmpty(); turn++) {
                    play.pass(Duration.ofMillis(25));
                }
            } finally {
                MassWork.swap(before);
            }

            assertThat(arrivals.removeLast().npcId()).isEqualTo(KEY_BOX);
            assertArrived(tomb, 2);
        }

        private Player reachTheSecondRoom(Tomb tomb) {
            final Player leader = enter(tomb);
            play.pass(Duration.ofMinutes(5));
            openTheBox(tomb, leader);
            openGate(tomb, 0, leader);
            arrivals.clear();
            openTheBox(tomb, leader);
            return leader;
        }

        @Test
        void tombs_shouldNotDisturbOneAnother() {
            final Player leader = reachTheSecondRoom(Tomb.CONQUERORS);
            final Player other = enter(Tomb.SAGES);
            play.pass(Duration.ofMinutes(5));
            arrivals.clear();

            openTheBox(Tomb.SAGES, other);
            assertArrived(Tomb.SAGES, 1);
            openGate(Tomb.CONQUERORS, 1, leader);

            assertThat(arrivals)
                    .containsExactly(new Monster(MYSTERIOUS_BOX, new Location(185681, -85573, -7216, 32768)));
            assertThat(gatesOpen).containsEntry(25150013, true).containsEntry(25150032, false);
        }

        /** Players have led it away. */
        @Test
        void shadow_shouldLeaveItsChests_whereverItFalls() {
            final Tomb tomb = Tomb.EMPERORS;
            final Player leader = enter(tomb);
            final Location outside = new Location(178_293, -84_607, -6_000);

            kill(leader, npc(tomb.shadow(), outside));

            verify(spawns).spawnNear(GHOST, outside);
            assertThat(arrivals.removeLast().npcId()).isEqualTo(GHOST);
            assertArrived(tomb, 8);
        }
    }

    @Nested
    class Gatekeepers {
        private final Tomb tomb = Tomb.CONQUERORS;

        @Test
        void gate_shouldCloseAfter15Seconds_andOpenOnceInARun() {
            final Player leader = enter(tomb);

            openGate(tomb, 0, leader);
            verify(speech).say(any(), eq(NpcStringId.THE_MONSTERS_HAVE_SPAWNED));
            play.pass(Duration.ofMillis(14_999));
            assertThat(gatesOpen).containsEntry(25150012, true);
            play.pass(Duration.ofMillis(1));
            assertThat(gatesOpen).containsEntry(25150012, false);

            arrivals.clear();
            openGate(tomb, 0, leader);
            assertThat(gatesOpen).doesNotContainValue(true);
            assertThat(arrivals).isEmpty();
            assertThat(pockets.of(leader)).containsEntry(CHAPEL_KEY, 1L);
            assertThat(play.pagesOf(leader)).hasSize(2);
        }

        @Test
        void gate_shouldStayShut_withoutAKey() {
            play.write("Gatekeeper-no.html", "%npcname% wants a key");
            final Player leader = enter(tomb);
            final Attackable gatekeeper = npc(31925, tomb.hall());
            when(gatekeeper.getName()).thenReturn("Keeper");

            play.click(leader, gatekeeper, "OPEN_GATE");

            assertThat(play.pagesOf(leader)).last().isEqualTo("Keeper wants a key");
            assertThat(gatesOpen).doesNotContainValue(true);
        }

        @Test
        void gate_shouldStayShut_forWhoIsNotAtTheQuest() {
            enter(tomb);
            final Player done = player();
            quest(done, false, true);

            openGate(tomb, 0, done);

            assertThat(gatesOpen).doesNotContainValue(true);
            assertThat(pockets.of(done)).containsEntry(CHAPEL_KEY, 1L);
            assertThat(play.pagesOf(done)).hasSize(1);
        }

        @Test
        void allKeys_shouldGo_withOneGate() {
            final Player leader = enter(tomb);
            pockets.give(leader, CHAPEL_KEY, 3);

            openGate(tomb, 0, leader);

            assertThat(pockets.of(leader)).doesNotContainKey(CHAPEL_KEY);
        }
    }

    @Nested
    class Inhabitants {
        private final Location place = Tomb.CONQUERORS.hall();

        @ParameterizedTest(name = "{0}")
        @ValueSource(ints = {18150, 18196, 18197, 18198, 18199, 18232, 18256, 25339, 25342, 25346, 25349})
        void inhabitant_shouldNotWander(int npcId) {
            final Attackable npc = npc(npcId, place);

            play.spawn(npc);

            verify(ai).letWander(npc, false);
        }

        @Test
        void victim_shouldRunAbout_andCryForHelp() {
            final Attackable victim = npc(18150, place);
            final Spawn home = mock(Spawn.class);
            when(home.getX()).thenReturn(1_000);
            when(home.getY()).thenReturn(2_000);
            when(victim.getSpawn()).thenReturn(home);
            when(victim.calculateDistance2D(home)).thenReturn(599.0);
            final Location reachable = new Location(1, 2, 3);
            when(movements.reachable(victim, 600, 2_400)).thenReturn(reachable);
            play.spawn(victim);
            verify(ai).pause(victim);
            verify(movements).run(victim);

            play.pass(Duration.ofMillis(999));
            rolls.addAll(List.of(-400, 400, 0, -400, 400, 2));
            play.pass(Duration.ofMillis(1));
            verify(movements).moveTo(victim, reachable);
            verify(speech).say(victim, NpcStringId.HELP_ME);

            when(victim.calculateDistance2D(home)).thenReturn(600.0);
            play.pass(Duration.ofMillis(2_999));
            assertThat(rolls).hasSize(3);
            play.pass(Duration.ofMillis(1));
            verify(movements).moveTo(any(), any());
            verify(speech).say(victim, NpcStringId.KEEP_PUSHING);

            when(victim.isDead()).thenReturn(true);
            play.pass(Duration.ofSeconds(3));
            verify(speech, times(2)).say(any(), any());
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "18196, 200126, THE_P_ATK_REDUCTION_DEVICE_HAS_NOW_BEEN_DESTROYED",
            "18197, 200127, THE_DEFENSE_REDUCTION_DEVICE_HAS_BEEN_DESTROYED",
            "18198, 200128, THE_POISON_DEVICE_HAS_NOW_BEEN_DESTROYED"
        })
        void charm_shouldEndItsEffect_whereTheKillerStands(int charmId, int zoneId, NpcStringId line) {
            final Player killer = player();
            final Attackable charm = npc(charmId, place);

            play.kill(killer, charm);
            assertThat(zonesOn).isEmpty();
            when(zone(zoneId).isInsideZone(killer)).thenReturn(true);
            play.kill(killer, charm);

            assertThat(zonesOn).isEqualTo(Map.of(zoneId, false));
            verify(speech, times(2)).say(charm, line);
        }

        /** The client has no line for the end of this device. */
        @Test
        void charmAgainstHealing_shouldTellThoseInTheRoom_whatIsOver() {
            final Player killer = player();
            final Player other = player();
            final Attackable charm = npc(18199, place);
            final ZoneType effect = zone(200129);
            when(effect.isInsideZone(killer)).thenReturn(true);
            when(effect.getPlayersInside()).thenReturn(List.of(killer, other));

            play.kill(killer, charm);

            assertThat(zonesOn).isEqualTo(Map.of(200129, false));
            for (Player inside : List.of(killer, other)) {
                verify(inside)
                        .tell(MessageShown.builder(MessageKey.THE_EFFECT_OF_S1_HAS_BEEN_REMOVED)
                                .skill(4624, 9)
                                .build());
            }
            verifyNoInteractions(speech);
        }

        @Test
        void statue_shouldTurnToStone_forFiveMinutes() {
            final SkillHolder stone = new SkillHolder(4616, 1);
            final Attackable statue = npc(18232, place);

            play.spawn(statue);
            verify(casting).cast(statue, statue, stone);
            verify(ai).neverReturn(statue);
            play.pass(Duration.ofMinutes(5).minusMillis(1));
            verify(casting, never()).end(any(), any());
            play.pass(Duration.ofMillis(1));

            verify(casting).end(statue, stone);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(ints = {300, 1_300})
        void treasureChest_shouldDropAdena(int adena) {
            final Player killer = player();
            final Attackable chest = npc(TREASURE_CHEST, place);
            rolls.add(adena);

            play.kill(killer, chest);

            verify(drops).drop(chest, killer, 57, adena);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(ints = {31921, 31922, 31923, 31924, 31452, 31453, 31454, 31919, 31920, 31925, 31934, 31944})
        void page_shouldOpen(int npcId) {
            final Player player = player();

            play.firstTalk(player, npc(npcId, place));

            assertThat(play.pagesOf(player)).containsExactly(npcId + ".html");
        }
    }

    @Test
    void statues_shouldCallEveryHour_atMinute55() {
        final Npc statue = npc(Tomb.JUDGES.statue(), new Location(1, 2, 3));
        when(spawns.find(Tomb.JUDGES.statue())).thenReturn(statue);
        play.pass(Duration.ofMinutes(55));
        play.start();

        play.pass(Duration.ofHours(1).minusMillis(1));
        verifyNoInteractions(speech);
        for (int hour = 1; hour <= 2; hour++) {
            play.pass(Duration.ofMillis(1));
            verify(speech, times(hour)).shout(statue, NpcStringId.YOU_MAY_NOW_ENTER_THE_SEPULCHER);
            verify(speech, times(hour))
                    .shout(
                            statue,
                            NpcStringId
                                    .IF_YOU_PLACE_YOUR_HAND_ON_THE_STONE_STATUE_IN_FRONT_OF_EACH_SEPULCHER_YOU_WILL_BE_ABLE_TO_ENTER);
            play.pass(Duration.ofHours(1).minusMillis(1));
        }
    }
}
