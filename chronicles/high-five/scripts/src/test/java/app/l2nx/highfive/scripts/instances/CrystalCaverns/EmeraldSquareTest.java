/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.Broadcast;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.TrapAction;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneExit;
import app.l2nx.highfive.mechanics.events.holders.actor.trap.OnTrapAction;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EmeraldSquareTest {
    private static final int CAVERNS = 10;
    private static final int LOHAN = 22_275;
    private static final int PROVO = 22_277;
    private static final int TOURMALINE = 22_292;
    private static final int DOLPH = 22_299;
    private static final int TEROD = 22_301;
    private static final int LAHM = 32_359;
    private static final int DARNEL = 25_531;
    private static final int TRAP = 18_378;
    private static final int[] MONSTERS = {
        22_280, 22_281, 22_283, 22_287, 22_288, 22_289, 22_293, 22_294, 22_295, 22_296, 22_297, 22_298, 22_302, 22_303,
        22_304
    };

    private static final int SECRET_KEY = 9_694;
    private static final int BLUE_CRYSTAL = 9_695;
    private static final int BLUE_CORAL_KEY = 9_698;

    private static final int FIRST_DOOR = 24_220_001;
    private static final int SECOND_DOOR = 24_220_002;
    private static final int THIRD_DOOR = 24_220_003;
    private static final int FOURTH_DOOR = 24_220_004;
    private static final Set<Integer> DOORS_OF_DARNEL = Set.of(24_220_005, 24_220_006);
    private static final int SECOND_ROOM = 20_105;
    private static final int THIRD_ROOM = 20_106;
    private static final int FOURTH_ROOM = 20_107;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Caverns caverns = mock(Caverns.class);
    private final Items items = mock(Items.class);
    private final Drops drops = mock(Drops.class);
    private final Map<Integer, ListenersContainer> zones = Map.of(
            SECOND_ROOM, new ListenersContainer(),
            THIRD_ROOM, new ListenersContainer(),
            FOURTH_ROOM, new ListenersContainer());
    private final Set<Integer> openDoors = new HashSet<>();

    private MockedStatic<ZoneManager> zoneManagers;
    private MockedStatic<Doors> doorActions;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;
    private Instance run;
    private Trap trap;

    @BeforeEach
    void setUp() {
        stageTheZones();
        doorActions = mockStatic(Doors.class);
        doorActions
                .when(() -> Doors.open(any()))
                .thenAnswer(call -> openDoors.add(call.<Door>getArgument(0).getId()));
        doorActions
                .when(() -> Doors.close(any()))
                .thenAnswer(call -> openDoors.remove(call.<Door>getArgument(0).getId()));

        stage = new DungeonStage();
        stage.group("square", 22_280, 22_281, 22_283, 22_287, 22_288, 22_289, 22_293, 22_295, 22_296);
        stage.group("secretRoom1", 22_288, 22_289, 22_297, 22_298);
        stage.group("secretRoom2", 22_303, 22_287, 22_288, 22_289);
        stage.group("secretRoom3", 22_302, 22_294, 22_293);
        stage.group("secretRoom4", 22_304, 22_294, 22_281, 22_283);
        when(stage.spawns().layTrap(anyInt(), any(), anyInt()))
                .thenAnswer(call -> layTrap(call.getArgument(0), call.getArgument(2)));
        play = stage.play(new EmeraldSquare(new Reflections(), caverns, stage.spawns(), items, drops));

        leader = stage.player("Leader");
        member = stage.player("Member");
        stage.party(leader, member);
        run = makeARun();
    }

    private void stageTheZones() {
        final ZoneManager manager = mock(ZoneManager.class);
        zones.forEach((number, listeners) -> {
            final ScriptZone zone = mock(ScriptZone.class);
            when(zone.addListener(any())).thenAnswer(added -> listeners.addListener(added.getArgument(0)));
            when(manager.getZoneById(number)).thenReturn(zone);
        });
        zoneManagers = mockStatic(ZoneManager.class);
        zoneManagers.when(ZoneManager::getInstance).thenReturn(manager);
    }

    private Trap layTrap(int npcId, int reflection) {
        final NpcTemplate template = NpcData.getInstance().getTemplate(npcId);
        trap = mock(Trap.class);
        when(trap.getId()).thenReturn(npcId);
        when(trap.getObjectId()).thenReturn(77);
        when(trap.getTemplate()).thenReturn(template);
        when(trap.getInstanceId()).thenReturn(reflection);
        return trap;
    }

    private Instance makeARun() {
        final ReflectionScope<Object> entrance = new Reflections().of(CAVERNS, Object.class, Object::new);
        WorldLoopExtension.runInPass(() -> entrance.enter(leader, new Location(143_348, 148_707, -11_972)));
        final Instance made = stage.dungeon();
        stage.put(member, made.getId());
        when(made.getDoor(anyInt())).thenAnswer(call -> aDoor(call.getArgument(0)));
        return made;
    }

    private Door aDoor(int number) {
        final Door door = mock(Door.class);
        when(door.getId()).thenReturn(number);
        when(door.isOpen()).thenAnswer(_ -> openDoors.contains(number));
        return door;
    }

    @AfterEach
    void close() {
        stage.close();
        doorActions.close();
        zoneManagers.close();
    }

    private List<Attackable> monsters() {
        return stage.npcs(MONSTERS).filter(npc -> !npc.isDead()).toList();
    }

    private void killAll(List<Attackable> npcs) {
        npcs.forEach(npc -> stage.kill(leader, npc));
    }

    private Attackable killLohan() {
        final Attackable lohan = stage.bring(LOHAN, run.getId());
        stage.kill(leader, lohan);
        return lohan;
    }

    private void walkToTheTrap() {
        killLohan();
        killAll(monsters());
        List.of(TOURMALINE, TEROD, TOURMALINE, DOLPH).forEach(guard -> stage.kill(leader, stage.last(guard)));
    }

    private void disarmTheTrap() {
        happen(
                trap.getTemplate(),
                OnTrapAction.builder()
                        .trap(trap)
                        .trigger(leader)
                        .action(TrapAction.TRAP_DISARMED)
                        .build());
    }

    private void comeInto(int zone, Creature creature) {
        happen(zones.get(zone), new OnCreatureZoneEnter(creature, null));
    }

    private void leave(int zone, Creature creature) {
        happen(zones.get(zone), new OnCreatureZoneExit(creature, null));
    }

    private void happen(ListenersContainer where, IBaseEvent event) {
        WorldLoopExtension.runInPass(
                () -> where.getListeners(event.getType()).forEach(listener -> listener.executeEvent(event, null)));
        // A handler that has failed turns the test red here.
        play.pass(Duration.ZERO);
    }

    private void giveKeys(Player player) {
        when(items.take(player, SECRET_KEY, 1)).thenReturn(true);
    }

    private void verifyNoKeyIsTaken() {
        verify(items, never()).take(any(), anyInt(), anyLong());
    }

    @Nested
    class Begin {
        @ParameterizedTest(name = "Provo is dead: {0}")
        @ValueSource(booleans = {false, true})
        void lohan_shouldFillTheSquare_andLeaveTheKey_whileProvoGoes(boolean isProvoDead) {
            final Attackable provo = stage.bring(PROVO, run.getId());
            if (isProvoDead) {
                stage.dieUntold(provo);
            }

            final Attackable lohan = killLohan();

            assertThat(stage.calledGroups()).containsExactly("square");
            verify(drops).drop(lohan, leader, BLUE_CORAL_KEY, 1);
            verify(stage.spawns()).despawn(provo);
        }

        @Test
        void lohan_shouldFillTheSquare_whenProvosBodyIsGone() {
            killLohan();

            assertThat(stage.calledGroups()).containsExactly("square");
        }
    }

    @Nested
    class Guards {
        @Test
        void guards_shouldComeOneAfterTheOther() {
            killLohan();
            final List<Attackable> square = monsters();
            killAll(square.subList(1, square.size()));
            assertThat(stage.npcs(TOURMALINE)).isEmpty();

            stage.kill(leader, square.getFirst());
            assertThatOnlyComes(TOURMALINE, new Location(148_202, 144_791, -12_235));

            stage.kill(leader, stage.last(TOURMALINE));
            assertThatOnlyComes(TEROD, new Location(147_777, 146_780, -12_281));

            stage.kill(leader, stage.last(TEROD));
            assertThatOnlyComes(TOURMALINE, new Location(143_694, 142_659, -11_882));

            stage.kill(leader, stage.last(TOURMALINE));
            assertThatOnlyComes(DOLPH, new Location(142_054, 143_288, -11_825));
            assertThat(trap).isNull();
        }

        private void assertThatOnlyComes(int guard, Location place) {
            verify(stage.spawns()).spawn(guard, place, run.getId());
            verify(stage.spawns()).spawn(anyInt(), any(), anyInt());
            clearInvocations(stage.spawns());
        }
    }

    @Nested
    class FirstRoom {
        @Test
        void dolph_shouldLeaveATrap_whoseShoutEverybodyInsideHears() {
            final Player outside = stage.player("Outside");

            walkToTheTrap();

            verify(stage.spawns()).layTrap(TRAP, new Location(143_680, 142_608, -11_886), run.getId());
            final NpcSpoke shout = NpcSpoke.builder()
                    .npcHandle(77)
                    .npcDisplayId(trap.getTemplate().getDisplayId())
                    .type(ChatType.NPC_SHOUT)
                    .line(NpcLine.localized(
                            NpcStringId.YOU_HAVE_FINALLY_COME_HERE_BUT_YOU_WILL_NOT_BE_ABLE_TO_FIND_THE_SECRET_ROOM))
                    .build();
            for (Player inside : List.of(leader, member)) {
                final ArgumentCaptor<Broadcast> told = ArgumentCaptor.forClass(Broadcast.class);
                verify(inside.getPort()).emitShared(told.capture());
                assertThat(told.getValue().event()).isEqualTo(shout);
            }
            verify(outside.getPort(), never()).emitShared(any());
        }

        @Test
        void disarmedTrap_shouldOpenTheRoom_whereLahmIs() {
            walkToTheTrap();
            assertThat(openDoors).isEmpty();

            disarmTheTrap();

            assertThat(openDoors).containsExactly(FIRST_DOOR);
            assertThat(stage.calledGroups()).containsExactly("square", "secretRoom1");
            verify(stage.spawns()).spawn(LAHM, new Location(142_110, 139_896, -11_888, 8_033), run.getId());
        }
    }

    @Nested
    class LockedRooms {
        @ParameterizedTest(name = "zone {0}: door {1}, {2}")
        @CsvSource({"20105, 24220002, secretRoom2", "20106, 24220003, secretRoom3", "20107, 24220004, secretRoom4"})
        void key_shouldOpenTheRoom_untilWhoHasUsedItLeaves_andFillItOnce(int zone, int door, String group) {
            walkToTheTrap();
            giveKeys(leader);

            for (int visit = 1; visit <= 2; visit++) {
                comeInto(zone, leader);

                assertThat(openDoors).containsExactly(door);
                assertThat(stage.calledGroups()).containsExactly("square", group);
                verify(items, times(visit)).take(leader, SECRET_KEY, 1);

                leave(zone, leader);

                assertThat(openDoors).isEmpty();
            }
        }

        @Test
        void room_shouldStayShut_withoutAKey() {
            walkToTheTrap();

            comeInto(SECOND_ROOM, leader);

            assertStaysShut();
        }

        @Test
        void room_shouldStayShut_beforeDolphIsDead() {
            killLohan();
            giveKeys(leader);

            comeInto(SECOND_ROOM, leader);

            assertStaysShut();
            verifyNoKeyIsTaken();
        }

        @Test
        void room_shouldStayShut_forWhoIsInNoRun() {
            walkToTheTrap();
            stage.put(leader, 0);
            giveKeys(leader);

            comeInto(SECOND_ROOM, leader);

            assertStaysShut();
            verifyNoKeyIsTaken();
        }

        @Test
        void room_shouldStayShut_forAMonster() {
            walkToTheTrap();

            comeInto(SECOND_ROOM, stage.bring(MONSTERS[0], run.getId()));

            assertStaysShut();
        }

        private void assertStaysShut() {
            assertThat(openDoors).isEmpty();
            assertThat(stage.calledGroups()).containsExactly("square");
        }

        @Test
        void openRoom_shouldTakeNoSecondKey_andStayOpenWhenAnotherOneLeaves() {
            walkToTheTrap();
            giveKeys(leader);
            giveKeys(member);
            comeInto(SECOND_ROOM, leader);

            comeInto(SECOND_ROOM, member);
            leave(SECOND_ROOM, member);

            verify(items, never()).take(eq(member), anyInt(), anyLong());
            assertThat(openDoors).containsExactly(SECOND_DOOR);
        }
    }

    @Nested
    class DarnelsHall {
        private void openTheLockedRooms() {
            walkToTheTrap();
            giveKeys(leader);
            List.of(SECOND_ROOM, THIRD_ROOM, FOURTH_ROOM).forEach(zone -> comeInto(zone, leader));
        }

        private void openEveryRoom() {
            openTheLockedRooms();
            disarmTheTrap();
        }

        @ParameterizedTest(name = "the last one is {0}")
        @ValueSource(ints = {22_298, 22_303, 22_302, 22_304})
        void darnel_shouldAppear_onlyWithTheLastOfAllFourRooms(int captain) {
            openEveryRoom();
            final Attackable last = stage.last(captain);
            killAll(monsters().stream().filter(monster -> monster != last).toList());
            assertThat(stage.npcs(DARNEL)).isEmpty();
            assertThat(openDoors).doesNotContainAnyElementsOf(DOORS_OF_DARNEL);

            stage.kill(leader, last);

            verify(stage.spawns()).spawn(DARNEL, new Location(152_759, 145_949, -12_588, 21_592), run.getId());
            assertThat(openDoors).containsAll(DOORS_OF_DARNEL);
        }

        @Test
        void darnel_shouldWaitForARoomThatNobodyHasOpened() {
            openTheLockedRooms();

            killAll(monsters());

            assertThat(stage.npcs(DARNEL)).isEmpty();
        }

        @Test
        void doors_shouldStayAsTheyAre_onceDarnelIsThere() {
            openEveryRoom();
            leave(SECOND_ROOM, leader);
            killAll(monsters());
            clearInvocations(items);

            leave(THIRD_ROOM, leader);
            comeInto(SECOND_ROOM, leader);

            assertThat(openDoors).contains(THIRD_DOOR, FOURTH_DOOR).doesNotContain(SECOND_DOOR);
            verifyNoKeyIsTaken();
        }

        @Test
        void kill_shouldEndTheWay_withTheBlueCrystal() {
            openEveryRoom();
            killAll(monsters());
            final Attackable darnel = stage.last(DARNEL);

            stage.kill(leader, darnel);

            verify(caverns)
                    .slain(
                            any(),
                            eq(new Kill(leader, darnel, false)),
                            eq(BLUE_CRYSTAL),
                            eq(new Location(152_761, 145_950, -12_588)));
        }
    }
}
