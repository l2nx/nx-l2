/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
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
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TumorHallsTest {
    private static final int TEMPLATE = 119;
    private static final int TUMOR = 18_708;
    private static final int DESTROYED_TUMOR = 32_535;
    private static final int WARD = 18_668;
    private static final int TEAR_OF_A_FREED_SOUL = 13_797;
    private static final Location ENTRANCE = new Location(1, 2, 3);
    private static final Location PLACE = new Location(10, 20, 30, 40);
    private static final int LEAST = 4;
    private static final int MOST = 6;

    private final Drops drops = mock(Drops.class);
    private final Movements movements = mock(Movements.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene screen = mock(Scene.class);
    private final ReflectionScope<Object> hall = new Reflections().of(TEMPLATE, Object.class, Object::new);
    private final Queue<Integer> draws = new ArrayDeque<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Items> payment;
    private DungeonStage stage;
    private TumorHalls halls;
    private Player leader;

    private static final class Nothing implements Script {
        @Override
        public void register(ScriptRegistration on) {}
    }

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(anyInt())).thenAnswer(_ -> draws.remove());
        bindings.add(
                FixedClockBinding.bind(new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC), () -> dice));
        payment = mockStatic(Items.class);
        bindings.add(payment);
        stage = new DungeonStage();
        bindings.add(stage);
        stage.play(new Nothing());
        halls = new TumorHalls(new Parties(), stage.spawns(), drops, movements, scenes);
        when(scenes.forPlayers(any())).thenReturn(screen);
        when(stage.spawns().spawn(anyInt(), any(), anyInt()))
                .thenAnswer(call -> standing(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
        doAnswer(call -> when(call.<Npc>getArgument(0).isSpawned()).thenReturn(false))
                .when(stage.spawns())
                .despawn(any());
        leader = stage.player("raider0");
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private Attackable standing(int npcId, Location place, int run) {
        final Attackable npc = stage.bring(npcId, run);
        when(npc.isSpawned()).thenReturn(true);
        when(npc.getLocation()).thenReturn(place);
        return npc;
    }

    private int run() {
        return WorldLoopExtension.callInPass(() -> {
            final InstanceWorld run = new InstanceWorld();
            run.setInstance(InstanceManager.getInstance().createDynamicInstance(TEMPLATE));
            InstanceManager.getInstance().addWorld(run);
            return run.getInstanceId();
        });
    }

    @Nested
    class Entry {
        /** Two parties; the leader of the first one leads the channel. */
        private List<Player> channel(int players) {
            final List<Player> raiders = new ArrayList<>(List.of(leader));
            IntStream.range(1, players)
                    .mapToObj(number -> stage.player("raider" + number))
                    .forEach(raiders::add);
            final CommandChannel channel = mock(CommandChannel.class);
            when(channel.getLeader()).thenReturn(leader);
            when(channel.isLeader(leader)).thenReturn(true);
            when(channel.getMemberCount()).thenReturn(players);
            doAnswer(call -> call.<List<Player>>getArgument(0).addAll(raiders))
                    .when(channel)
                    .collectMembers(any());
            for (List<Player> members :
                    List.of(raiders.subList(0, players / 2), raiders.subList(players / 2, players))) {
                final Party party = stage.party(
                        members.getFirst(), members.subList(1, members.size()).toArray(Player[]::new));
                when(party.isInCommandChannel()).thenReturn(true);
                when(party.getCommandChannel()).thenReturn(channel);
            }
            return raiders;
        }

        @Test
        void leader_shouldReadWhatTheHallSays_withoutAChannel() {
            stage.party(leader, stage.player("member"));

            final EntryOutcome outcome = WorldLoopExtension.callInPass(() -> halls.enter(
                    leader, hall, ENTRANCE, LEAST, MOST, MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER));

            assertThat(outcome).isEqualTo(EntryOutcome.REFUSED);
            verify(leader).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
        }

        private EntryOutcome enter(Player player) {
            return WorldLoopExtension.callInPass(() -> halls.enter(
                    player,
                    hall,
                    ENTRANCE,
                    LEAST,
                    MOST,
                    EntryRule.meeting(raider -> !raider.isDead(), MessageKey.C1_MAY_NOT_RE_ENTER_YET)));
        }

        private void assertRefused(MessageShown refusal) {
            assertThat(enter(leader)).isEqualTo(EntryOutcome.REFUSED);

            verify(leader).tell(refusal);
            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        private static MessageShown naming(MessageKey refusal, String name) {
            return MessageShown.builder(refusal).player(name).build();
        }

        @Test
        void enter_shouldAnswerOnlyTheLeaderOfAChannel() {
            enter(leader);
            verify(leader).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);

            final Player member = stage.player("member");
            stage.party(leader, member);
            enter(member);
            verify(member).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            enter(leader);
            verify(leader)
                    .tell(MessageKey.YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL);

            final Player leaderOfTheSecondParty = channel(LEAST).get(LEAST / 2);
            enter(leaderOfTheSecondParty);
            verify(leaderOfTheSecondParty).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        @ParameterizedTest(name = "{0} players: {1}")
        @CsvSource({"3, REFUSED", "4, NEW", "6, NEW", "7, REFUSED"})
        void channel_shouldBeOfTheSizeAskedFor(int players, EntryOutcome expected) {
            final List<Player> raiders = channel(players);

            assertThat(enter(leader)).isEqualTo(expected);

            if (expected == EntryOutcome.NEW) {
                final int run = stage.dungeon().getId();
                raiders.forEach(raider -> verify(raider).teleToLocation(ENTRANCE, run, 0));
            } else {
                verify(leader)
                        .tell(MessageShown.of(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY));
            }
        }

        @ParameterizedTest(name = "level {0}: {1}")
        @CsvSource({"74, REFUSED", "75, NEW", "85, NEW", "86, REFUSED"})
        void raiders_shouldBeOfLevel75To85(int level, EntryOutcome expected) {
            when(channel(LEAST).getLast().getLevel()).thenReturn(level);

            assertThat(enter(leader)).isEqualTo(expected);
        }

        @Test
        void raiders_shouldStandWithin1000OfTheirLeader() {
            final Player last = channel(LEAST).getLast();
            when(last.getZ()).thenReturn(1_001);
            assertRefused(naming(
                    MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED,
                    "raider3"));

            when(last.getZ()).thenReturn(1_000);

            assertThat(enter(leader)).isEqualTo(EntryOutcome.NEW);
        }

        @Test
        void raiders_shouldMeetWhatTheHallAsksFor() {
            when(channel(LEAST).getLast().isDead()).thenReturn(true);

            assertRefused(naming(MessageKey.C1_MAY_NOT_RE_ENTER_YET, "raider3"));
        }

        @Test
        void gameMaster_shouldEnterAlone() {
            when(leader.isGM()).thenReturn(true);

            assertThat(enter(leader)).isEqualTo(EntryOutcome.NEW);
        }
    }

    @Nested
    class Tumors {
        @ParameterizedTest(name = "draws {0}, {1}, {2}: {3}")
        @CsvSource({"0, 0, 0, 1", "1, 1, 0, 2", "1, 2, 2, 3", "1, 2, 3, 4"})
        void spring_shouldBringOneToFourMonsters(int second, int third, int fourth, int expected) {
            final Npc ward = standing(WARD, PLACE, run());
            // Whether there is one more, and then its kind.
            draws.addAll(List.of(0, 1, second, 0, third, 0, fourth, 0, 3));

            WorldLoopExtension.runInPass(() -> halls.spring(ward, 22_516, 22_520));

            assertThat(stage.npcs(22_516, 22_520)).hasSize(expected).allSatisfy(monster -> {
                assertThat(monster.getLocation()).isEqualTo(PLACE);
                assertThat(monster.getInstanceId()).isEqualTo(ward.getInstanceId());
            });
            assertThat(stage.npcs(22_520)).hasSize(1);
            verify(stage.spawns(), never()).despawn(any());
        }

        @ParameterizedTest(name = "dead: {0}")
        @ValueSource(booleans = {true, false})
        void spring_shouldBringNobody_whenTheWardIsDeadOrGone(boolean dead) {
            final Npc ward = standing(WARD, PLACE, run());
            when(ward.isDead()).thenReturn(dead);
            when(ward.isSpawned()).thenReturn(dead);

            WorldLoopExtension.runInPass(() -> halls.spring(ward, 22_516));

            assertThat(stage.npcs(22_516)).isEmpty();
        }

        @ParameterizedTest(name = "a draw of {0}: {1} tears")
        @CsvSource({"0, 2", "3, 5"})
        void destroy_shouldLeaveTears_andADestroyedTumorInItsPlace(int draw, int tears) {
            final Npc tumor = standing(TUMOR, PLACE, run());
            draws.add(draw);

            final Npc destroyed = WorldLoopExtension.callInPass(
                    () -> halls.destroy(Kill.builder().npc(tumor).player(leader).build()));

            verify(drops).drop(tumor, leader, TEAR_OF_A_FREED_SOUL, tears);
            verify(stage.spawns()).despawn(tumor);
            assertThat(destroyed).isSameAs(stage.last(DESTROYED_TUMOR));
            verify(stage.spawns()).spawn(DESTROYED_TUMOR, PLACE, tumor.getInstanceId());
        }

        @Test
        void revive_shouldPutALivingTumorInThePlaceOfTheDestroyedOne() {
            final Npc destroyed = standing(DESTROYED_TUMOR, PLACE, run());

            final Npc tumor = WorldLoopExtension.callInPass(() -> halls.revive(destroyed));

            verify(stage.spawns()).despawn(destroyed);
            assertThat(tumor).isSameAs(stage.last(TUMOR));
            verify(stage.spawns()).spawn(TUMOR, PLACE, destroyed.getInstanceId());
        }
    }

    @Nested
    class Way {
        private static final Location ELSEWHERE = new Location(50, 60, 70, 80);

        private Player member;
        private int run;

        @BeforeEach
        void stand() {
            run = run();
            member = stage.player("member");
            final Party party = stage.party(leader, member);
            when(party.membersNear(leader, 500)).thenReturn(List.of(leader, member));
            stage.put(leader, run);
            stage.put(member, run);
            standing(DESTROYED_TUMOR, PLACE, run);
            standing(DESTROYED_TUMOR, ELSEWHERE, run);
            payment.when(() -> Items.charge(any(ItemProcessType.class), any(), anyInt(), anyLong(), any()))
                    .thenReturn(true);
        }

        private void lead(Player player, int fewest) {
            WorldLoopExtension.runInPass(() -> halls.lead(player, hall, fewest));
        }

        @Test
        void lead_shouldTakeWhoIsNearToATumorByChance_forATearOfTheLeader() {
            draws.add(1);

            lead(leader, 2);

            final InOrder order = inOrder(screen, movements);
            order.verify(screen)
                    .screenLine(
                            NpcStringId.S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR,
                            Duration.ofSeconds(8),
                            "raider0");
            order.verify(movements).teleportNear(leader, ELSEWHERE);
            order.verify(movements).teleportNear(member, ELSEWHERE);
            payment.verify(() -> Items.charge(ItemProcessType.FEE, leader, TEAR_OF_A_FREED_SOUL, 1, leader));
        }

        @Test
        void leadsAParty_shouldBeTrueOfNobodyAloneAndOfNoMember() {
            final Player alone = stage.player("alone");

            WorldLoopExtension.runInPass(() -> {
                assertThat(halls.leadsAParty(leader)).isTrue();
                assertThat(halls.leadsAParty(member)).isFalse();
                assertThat(halls.leadsAParty(alone)).isFalse();
            });
        }

        @Test
        void bring_shouldKeepThoseNearTheLeaderInTheReflection_whereverThePlaceIs() {
            final Party party = leader.getParty();
            when(party.membersNear(leader, 400)).thenReturn(List.of(leader));

            WorldLoopExtension.runInPass(() -> halls.bring(leader, new Location(1, 2, 3, 4), 400));

            verify(movements).teleportNear(leader, new Location(1, 2, 3, 4, run));
            verifyNoMoreInteractions(movements);
        }

        @Test
        void lead_shouldTakeNobody_withoutATear() {
            payment.when(() -> Items.charge(any(ItemProcessType.class), any(), anyInt(), anyLong(), any()))
                    .thenReturn(false);

            lead(leader, 2);

            verifyNoInteractions(movements, screen);
        }

        @Test
        void lead_shouldTakeNothing_whenTooFewTumorsAreDestroyed() {
            lead(leader, 3);

            payment.verifyNoInteractions();
            verifyNoInteractions(movements);
        }

        @Test
        void lead_shouldTakeNothing_fromWhoLeadsNoParty() {
            lead(member, 2);
            when(member.getParty()).thenReturn(null);
            lead(member, 2);

            payment.verifyNoInteractions();
            verifyNoInteractions(movements);
        }
    }
}
