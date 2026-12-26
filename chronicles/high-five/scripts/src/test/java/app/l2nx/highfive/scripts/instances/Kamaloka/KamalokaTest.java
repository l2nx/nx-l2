/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.Kamaloka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.apache.commons.lang3.ArrayUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KamalokaTest {
    private static final int BATHIS = 30_332;
    private static final List<Integer> CAPTAINS = List.of(BATHIS, 30_071, 30_916, 30_196, 31_981, 31_340);
    private static final int ESCAPE_DEVICE = 32_496;
    private static final String HALL_23 = "0";
    private static final int BOSS_OF_HALL_23 = 18_554;
    private static final String LABYRINTH_29 = "2";

    private static final int RUN = 300_001;
    private static final int FIVE_MINUTES = 300_000;
    private static final Location AT_THE_CAPTAIN = new Location(100, 200, 300);

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Casting casting = mock(Casting.class);
    private final Movements movements = mock(Movements.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final Map<Integer, Player> players = new HashMap<>();
    private final Map<String, List<Integer>> groups = new HashMap<>();

    private final List<Attackable> npcs = new ArrayList<>();
    private final List<ViewEvent> toldToTheParty = new ArrayList<>();
    private MockedStatic<Reentries> reentries;
    private Instance instance;
    private InstanceWorld run;
    private ScriptPlay play;
    private Player leader;
    private Player mate;

    @BeforeEach
    void setUp() {
        stageTheReflections();
        reentries = open(Reentries.class);
        open(Replication.class)
                .when(() -> Replication.tell(any(Iterable.class), any(ViewEvent.class)))
                .then(call -> toldToTheParty.add(call.getArgument(1)));
        open(Parting.class).when(() -> Parting.sendAway(any(), any(), any())).then(call -> {
            final Predicate<Player> stillDue = call.getArgument(1);
            call.<List<Player>>getArgument(0).stream().filter(stillDue).forEach(call.<Consumer<Player>>getArgument(2));
            return null;
        });
        open(World.class).when(() -> World.getPlayer(anyInt())).then(call -> players.get(call.<Integer>getArgument(0)));

        play = new ScriptPlay(new Kamaloka(new Reflections(), new Parties(), spawns, casting, movements));
        leader = person("Leader");
        mate = person("Mate");
    }

    private void stageTheReflections() {
        open(InstanceManager.class).when(InstanceManager::getInstance).thenReturn(manager);
        when(manager.createDynamicInstance(anyInt())).thenAnswer(call -> openARun(call.getArgument(0)));
        when(manager.getInstance(RUN)).thenAnswer(_ -> instance);
        when(manager.getWorld(RUN)).thenAnswer(_ -> run);
        when(manager.getPlayerWorld(any()))
                .thenAnswer(call -> (run != null) && run.isAllowed(call.getArgument(0)) ? run : null);
        doAnswer(call -> run = call.getArgument(0)).when(manager).addWorld(any());
    }

    private Instance openARun(int template) {
        final Life life = Lives.begin();
        when(manager.lifeOf(RUN)).thenReturn(life);
        instance = mock(Instance.class);
        when(instance.getId()).thenReturn(RUN);
        when(instance.getTemplateId()).thenReturn(template);
        when(instance.spawnGroup(anyString()))
                .thenAnswer(call -> groups.getOrDefault(call.<String>getArgument(0), List.of()).stream()
                        .map(this::bring)
                        .toList());
        when(instance.getNpc(anyInt()))
                .thenAnswer(call -> npcs.stream()
                        .filter(npc -> npc.getId() == call.<Integer>getArgument(0))
                        .findFirst()
                        .orElse(null));
        doAnswer(call -> npcs.stream()
                        .filter(npc -> ArrayUtils.contains(call.<int[]>getArgument(1), npc.getId()))
                        .filter(npc -> !call.<Boolean>getArgument(2) || !npc.isDead())
                        .map(call.<List<Npc>>getArgument(3)::add)
                        .count())
                .when(instance)
                .collectNpcs(any(), any(int[].class), anyBoolean(), any());
        return instance;
    }

    @AfterEach
    void close() {
        play.close();
        statics.forEach(MockedStatic::close);
    }

    private <T> MockedStatic<T> open(Class<T> type) {
        final MockedStatic<T> opened = mockStatic(type);
        statics.add(opened);
        return opened;
    }

    private Attackable bring(int id) {
        final Attackable npc = play.npc(id);
        final int handle = 1_000 + npcs.size();
        final Spawn place = mock(Spawn.class);
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getInstanceId()).thenReturn(RUN);
        when(npc.getSpawn()).thenReturn(place);
        npcs.add(npc);
        return npc;
    }

    private void slay(Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        play.die(npc);
    }

    private Player person(String name) {
        final Player person = play.player();
        final int handle = players.size() + 1;
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn(name);
        final GameClient client = mock(GameClient.class, RETURNS_DEEP_STUBS);
        when(client.getFloodProtectors().admits(any())).thenReturn(true);
        when(person.getObjectId()).thenReturn(handle);
        when(person.getAppearance()).thenReturn(appearance);
        when(person.getClient()).thenReturn(client);
        when(person.getLevel()).thenReturn(23);
        when(person.getX()).thenReturn(AT_THE_CAPTAIN.getX());
        when(person.getY()).thenReturn(AT_THE_CAPTAIN.getY());
        when(person.getZ()).thenReturn(AT_THE_CAPTAIN.getZ());
        doAnswer(call -> {
                    when(person.getInstanceId()).thenReturn(call.getArgument(1));
                    return null;
                })
                .when(person)
                .teleToLocation(any(), anyInt(), anyInt());
        players.put(handle, person);
        return person;
    }

    private static void unite(Player... members) {
        final Party party = mock(Party.class);
        when(party.getMembers()).thenReturn(List.of(members));
        when(party.isLeader(members[0])).thenReturn(true);
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
            when(member.isInParty()).thenReturn(true);
        }
    }

    private Player[] partyOf(int size) {
        final Player[] party = Stream.concat(
                        Stream.of(leader, mate),
                        IntStream.range(2, size).mapToObj(number -> person("Member " + number)))
                .toArray(Player[]::new);
        unite(party);
        return party;
    }

    private static void setLevel(int level, Player... members) {
        Stream.of(members).forEach(member -> when(member.getLevel()).thenReturn(level));
    }

    private void isRefusedFor(MessageKey reason, Player member) {
        assertThat(toldToTheParty)
                .containsExactly(MessageShown.builder(reason)
                        .player(member.getAppearance().getVisibleName())
                        .build());
        nobodyEntered();
    }

    private void nobodyEntered() {
        verify(manager, never()).createDynamicInstance(anyInt());
        players.values().forEach(player -> verify(player, never()).teleToLocation(any(), anyInt(), anyInt()));
    }

    @Nested
    class Entry {
        @ParameterizedTest(name = "captain {0}")
        @ValueSource(ints = {BATHIS, 30_071, 30_916, 30_196, 31_981, 31_340})
        void captain_shouldShowThePageWithItsDungeons(int captain) {
            play.talk(leader, captain);

            assertThat(play.pagesOf(leader)).containsExactly(captain + ".htm");
        }

        @ParameterizedTest(name = "link {0}: level {3}")
        @CsvSource({
            "0,  30332, 57,  23, -88429, -220629, -7903,  6",
            "1,  30332, 58,  26, -82464, -219532, -7899,  6",
            "2,  30332, 73,  29, -10700, -174882, -10936, 9",
            "3,  30071, 60,  33, -89683, -213573, -8106,  6",
            "4,  30071, 61,  36, -81413, -213568, -8104,  6",
            "5,  30071, 74,  39, -10700, -174882, -10936, 9",
            "6,  30916, 63,  43, -89759, -206143, -8120,  6",
            "7,  30916, 64,  46, -81415, -206078, -8107,  6",
            "8,  30916, 75,  49, -10700, -174882, -10936, 9",
            "9,  30196, 66,  53, -56999, -219856, -8117,  6",
            "10, 30196, 67,  56, -48794, -220261, -8075,  6",
            "11, 30196, 76,  59, -10700, -174882, -10936, 9",
            "12, 31981, 69,  63, -56940, -212939, -8072,  6",
            "13, 31981, 70,  66, -55566, -206139, -8120,  6",
            "14, 31981, 77,  69, -10700, -174882, -10936, 9",
            "15, 31340, 72,  73, -49805, -206139, -8117,  6",
            "16, 31340, 78,  78, -10700, -174882, -10936, 9",
            "17, 31340, 79,  81, -10700, -174882, -10936, 9",
            "18, 31340, 134, 83, 22003,  -174886, -10900, 9"
        })
        void fullParty_shouldEnterTheDungeonOfTheLink_atItsCaptainOnly(
                String link, int captain, int template, int level, int x, int y, int z, int mostPlayers)
                throws IOException {
            final Player[] party = partyOf(mostPlayers);
            setLevel(level, party);
            groups.put("firstRoom", Collections.nCopies(9, 1));

            CAPTAINS.stream().filter(other -> other != captain).forEach(other -> play.click(leader, other, link));
            nobodyEntered();
            play.click(leader, captain, link);

            verify(manager).createDynamicInstance(template);
            for (Player member : party) {
                verify(member).teleToLocation(new Location(x, y, z), RUN, 0);
            }
            assertThat(Files.readString(Path.of("data/scripts/instances/Kamaloka", captain + ".htm")))
                    .containsPattern("Script Kamaloka " + link + "\">[^<]*\\(level " + level + "\\)");
        }

        @ParameterizedTest(name = "link {0}: {1} players")
        @CsvSource({"0, 7", "2, 10"})
        void party_shouldBeRefused_whenItIsTooBig(String link, int size) {
            partyOf(size);

            play.click(leader, BATHIS, link);

            verify(leader).tell(MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT);
            nobodyEntered();
        }

        @Test
        void player_shouldBeRefused_withoutAParty() {
            play.click(leader, BATHIS, HALL_23);

            verify(leader).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            nobodyEntered();
        }

        @Test
        void member_shouldBeRefused_whenItDoesNotLead() {
            unite(leader, mate);

            play.click(mate, BATHIS, HALL_23);

            verify(mate).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            nobodyEntered();
        }

        @ParameterizedTest(name = "level {0}")
        @ValueSource(ints = {17, 29})
        void party_shouldBeRefused_whenAMemberIsSixLevelsAway(int level) {
            unite(leader, mate);
            setLevel(level, mate);

            play.click(leader, BATHIS, HALL_23);

            isRefusedFor(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY, mate);
        }

        @ParameterizedTest(name = "level {0}")
        @ValueSource(ints = {18, 28})
        void party_shouldEnter_withAMemberFiveLevelsAway(int level) {
            unite(leader, mate);
            setLevel(level, mate);

            play.click(leader, BATHIS, HALL_23);

            verify(mate).teleToLocation(any(), anyInt(), anyInt());
        }

        @Test
        void party_shouldBeRefused_whenAMemberIsFarFromTheLeader() {
            unite(leader, mate);
            when(mate.getX()).thenReturn(AT_THE_CAPTAIN.getX() + 1_001);

            play.click(leader, BATHIS, HALL_23);

            isRefusedFor(MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED, mate);
        }

        @ParameterizedTest(name = "link {0} after a run in the template {1}")
        @CsvSource({
            "0, 58", "0, 60", "0, 61", "0, 63", "0, 64", "0, 66", "0, 67", "0, 69", "0, 70", "0, 72", "1, 57", "2, 74",
            "2, 75", "2, 76", "2, 77", "2, 78", "2, 79", "2, 134"
        })
        void party_shouldBeRefused_afterARunOfAMemberInAnyDungeonOfTheKind(String link, int played) {
            unite(leader, mate);
            setLevel(26, leader, mate);
            reentries.when(() -> Reentries.lockedNow(mate)).thenReturn(List.of(played));

            play.click(leader, BATHIS, link);

            isRefusedFor(MessageKey.C1_MAY_NOT_RE_ENTER_YET, mate);
        }

        @ParameterizedTest(name = "link {0} after a run in the template {1}")
        @CsvSource({"0, 73", "2, 57"})
        void party_shouldEnter_afterARunOfAMemberInTheOtherKind(String link, int played) {
            unite(leader, mate);
            setLevel(26, leader, mate);
            groups.put("firstRoom", List.of(1));
            reentries.when(() -> Reentries.lockedNow(mate)).thenReturn(List.of(played));

            play.click(leader, BATHIS, link);

            verify(mate).teleToLocation(any(), anyInt(), anyInt());
        }
    }

    @Nested
    class Return {
        private static final Location ENTRANCE = new Location(-88_429, -220_629, -7_903);

        @BeforeEach
        void everybodyHasLeftTheHall() {
            unite(leader, mate);
            play.click(leader, BATHIS, HALL_23);
            for (Player player : List.of(leader, mate)) {
                when(player.getInstanceId()).thenReturn(0);
                clearInvocations(player);
            }
            clearInvocations(manager, instance);
        }

        @Test
        void member_shouldGoBackAlone_intoTheRunAsItIs() {
            play.click(mate, BATHIS, HALL_23);

            verify(mate).teleToLocation(ENTRANCE, RUN, 0);
            verify(leader, never()).teleToLocation(any(), anyInt(), anyInt());
            verify(manager, never()).createDynamicInstance(anyInt());
            verify(instance, never()).spawnGroup(anyString());
            verify(instance, never()).setExitLoc(any());
        }

        @Test
        void member_shouldBeRefused_whenItHasOutgrownTheHall() {
            setLevel(29, mate);

            play.click(mate, BATHIS, HALL_23);

            verify(mate)
                    .tell(MessageShown.builder(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY)
                            .player("Mate")
                            .build());
            nobodyEntered();
        }

        @Test
        void gameMaster_shouldGoBack_whateverTheLevel() {
            setLevel(85, mate);
            when(mate.isGM()).thenReturn(true);

            play.click(mate, BATHIS, HALL_23);

            verify(mate).teleToLocation(ENTRANCE, RUN, 0);
        }
    }

    @Nested
    class Hall {
        @ParameterizedTest(name = "link {0}: boss {3}")
        @CsvSource({
            "0,  30332, 23, 18554",
            "1,  30332, 26, 18555",
            "3,  30071, 33, 18558",
            "4,  30071, 36, 18559",
            "6,  30916, 43, 18562",
            "7,  30916, 46, 18564",
            "9,  30196, 53, 18566",
            "10, 30196, 56, 18568",
            "12, 31981, 63, 18571",
            "13, 31981, 66, 18573",
            "15, 31340, 73, 18577"
        })
        void boss_shouldTakeTheRunOfTheDay_andCloseTheHallFiveMinutesLater_orOnceItIsEmpty(
                String link, int captain, int level, int bossId) {
            unite(leader, mate);
            setLevel(level, leader, mate);
            groups.put("boss", List.of(bossId));
            play.click(leader, captain, link);
            final Attackable boss = npcs.getFirst();
            verify(instance, never()).setDuration(anyInt());

            slay(boss);

            reentries.verify(() -> Reentries.lockRunOf(boss));
            verify(instance).setDuration(FIVE_MINUTES);
            verify(instance).setEmptyDestroyTime(0);
        }

        @Test
        void hall_shouldHaveNothingButItsBoss_andPutOutWhereTheLeaderStood() {
            unite(leader, mate);

            play.click(leader, BATHIS, HALL_23);

            final ArgumentCaptor<String> appeared = ArgumentCaptor.captor();
            verify(instance).spawnGroup(appeared.capture());
            assertThat(appeared.getValue()).isEqualTo("boss");
            verify(instance).setExitLoc(AT_THE_CAPTAIN);
        }

        @Test
        void boss_shouldTakeNothing_outsideOfAHall() {
            play.die(play.npc(BOSS_OF_HALL_23));

            reentries.verify(() -> Reentries.lockRunOf(any()), never());
        }
    }

    @Nested
    class Labyrinth {
        private static final int FIRST_ROOM = 22_486;
        private static final int BOSS = 29_129;
        private static final int FIRST_ROOM_GONE = 5_699;
        private static final int SECOND_ROOM_GONE = 5_700;
        private static final int SMALL_BOSS_GONE = 5_701;

        @BeforeEach
        void fillTheFirst() {
            groups.put("firstRoom", Collections.nCopies(9, FIRST_ROOM));
            groups.put("boss", List.of(BOSS));
            groups.put("wayOut", List.of(ESCAPE_DEVICE));
            unite(leader, mate);
            setLevel(29, leader, mate);
        }

        private List<Attackable> all(int id) {
            return npcs.stream().filter(npc -> npc.getId() == id).toList();
        }

        private Npc shaman() {
            final ArgumentCaptor<Npc> shaman = ArgumentCaptor.captor();
            verify(spawns).neverBringBack(shaman.capture());
            return shaman.getValue();
        }

        private List<Attackable> othersOfTheFirstRoom(int id, Npc shaman) {
            return all(id).stream().filter(npc -> npc != shaman).toList();
        }

        @ParameterizedTest(name = "link {0}: boss {6}")
        @CsvSource({
            "2,  30332, 29, 22486, 22487, 25616, 29129, 1",
            "5,  30071, 39, 22489, 22490, 25617, 29132, 2",
            "8,  30916, 49, 22492, 22493, 25618, 29135, 3",
            "11, 30196, 59, 22495, 22496, 25619, 29138, 4",
            "14, 31981, 69, 22498, 22499, 25620, 29141, 5",
            "16, 31340, 78, 22501, 22502, 25621, 29144, 6",
            "17, 31340, 81, 22504, 22505, 25622, 29147, 7",
            "18, 31340, 83, 25707, 25708, 25709, 25710, 7"
        })
        void rooms_shouldWeakenTheBoss_oneAfterTheOther(
                String link,
                int captain,
                int level,
                int firstRoom,
                int secondRoom,
                int smallBossId,
                int bossId,
                int skillLevel) {
            setLevel(level, leader, mate);
            groups.put("firstRoom", Collections.nCopies(9, firstRoom));
            groups.put("secondRoom", Collections.nCopies(5, secondRoom));
            groups.put("miniboss", List.of(smallBossId));
            groups.put("boss", List.of(bossId));
            play.click(leader, captain, link);
            final List<Attackable> boss = all(bossId);
            final Npc shaman = shaman();

            othersOfTheFirstRoom(firstRoom, shaman).forEach(KamalokaTest.this::slay);
            verifyNoInteractions(casting);
            slay((Attackable) shaman);
            verify(casting).strikeEach(boss, new SkillHolder(FIRST_ROOM_GONE, skillLevel));

            all(secondRoom).stream().skip(1).forEach(KamalokaTest.this::slay);
            verifyNoMoreInteractions(casting);
            slay(all(secondRoom).getFirst());
            verify(casting).strikeEach(boss, new SkillHolder(SECOND_ROOM_GONE, skillLevel));
            reentries.verify(() -> Reentries.lockRunOf(any()), never());

            final Attackable smallBoss = all(smallBossId).getFirst();
            slay(smallBoss);
            verify(casting).strikeEach(boss, new SkillHolder(SMALL_BOSS_GONE, skillLevel));
            reentries.verify(() -> Reentries.lockRunOf(smallBoss));
            verify(instance, never()).setDuration(anyInt());

            slay(boss.getFirst());
            reentries.verify(() -> Reentries.lockRunOf(boss.getFirst()));
            verify(instance).setDuration(FIVE_MINUTES);
            verifyNoMoreInteractions(casting);
        }

        @Test
        void rooms_shouldWeakenNobody_whenTheBossIsGone() {
            final int secondRoom = 22_487;
            final int smallBoss = 25_616;
            groups.put("secondRoom", List.of(secondRoom));
            groups.put("miniboss", List.of(smallBoss));
            play.click(leader, BATHIS, LABYRINTH_29);
            final Attackable boss = all(BOSS).getFirst();
            slay(boss);
            npcs.remove(boss);

            slay((Attackable) shaman());
            slay(all(secondRoom).getFirst());
            slay(all(smallBoss).getFirst());

            verifyNoInteractions(casting);
        }

        @Test
        void firstRoom_shouldFillAgain_untilItsShamanIsDead() {
            play.click(leader, BATHIS, LABYRINTH_29);
            final Npc shaman = shaman();
            final List<Attackable> others = othersOfTheFirstRoom(FIRST_ROOM, shaman);
            slay(others.getFirst());
            others.forEach(other -> verify(other.getSpawn(), never()).stopRespawn());

            slay((Attackable) shaman);

            others.forEach(other -> verify(other.getSpawn()).stopRespawn());
        }

        @Test
        void shaman_shouldBeAnyOfTheFirstRoom() {
            final Set<Integer> places = new HashSet<>();
            for (int entry = 0; entry < 30; entry++) {
                run = null;
                npcs.clear();
                clearInvocations(spawns);
                List.of(leader, mate)
                        .forEach(player -> when(player.getInstanceId()).thenReturn(0));
                play.click(leader, BATHIS, LABYRINTH_29);
                places.add(all(FIRST_ROOM).indexOf(shaman()));
            }

            assertThat(places).hasSizeGreaterThan(4);
        }

        @Test
        void escapeDevice_shouldOfferTheWayOut_toTheLeaderOnly() {
            play.click(leader, BATHIS, LABYRINTH_29);
            final Player alone = person("Alone");

            Stream.of(leader, mate, alone)
                    .forEach(player -> play.firstTalk(player, all(ESCAPE_DEVICE).getFirst()));

            assertThat(play.pagesOf(leader)).containsExactly("32496.htm");
            assertThat(play.pagesOf(mate)).containsExactly("32496-no.htm");
            assertThat(play.pagesOf(alone)).containsExactly("32496-no.htm");
        }

        @Test
        void escapeDevice_shouldTakeOutThePartyInside_whoStaysInTheRun() {
            final Player outside = person("Outside");
            setLevel(29, outside);
            unite(leader, mate, outside);
            play.click(leader, BATHIS, LABYRINTH_29);
            when(outside.getInstanceId()).thenReturn(0);

            play.talk(leader, all(ESCAPE_DEVICE).getFirst());

            verify(movements).teleport(leader, AT_THE_CAPTAIN, 0);
            verify(movements).teleport(mate, AT_THE_CAPTAIN, 0);
            verifyNoMoreInteractions(movements);
            assertThat(WorldLoopExtension.<Boolean>callInPass(() -> run.isAllowed(mate)))
                    .isTrue();
        }

        @Test
        void escapeDevice_shouldTakeOutNobody_forAnyoneElse() {
            play.click(leader, BATHIS, LABYRINTH_29);
            final Player stranger = person("Stranger");
            unite(stranger, person("Friend"));

            Stream.of(mate, stranger)
                    .forEach(player -> play.talk(player, all(ESCAPE_DEVICE).getFirst()));

            verifyNoInteractions(movements);
        }
    }
}
