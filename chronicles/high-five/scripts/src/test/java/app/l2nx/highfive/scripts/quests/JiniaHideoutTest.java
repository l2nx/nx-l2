/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q10284_AcquisitionOfDivineSword.Q10284_AcquisitionOfDivineSword;
import app.l2nx.highfive.scripts.quests.Q10285_MeetingSirra.Q10285_MeetingSirra;
import app.l2nx.highfive.scripts.quests.Q10286_ReunionWithSirra.Q10286_ReunionWithSirra;
import app.l2nx.highfive.scripts.quests.Q10287_StoryOfThoseLeft.Q10287_StoryOfThoseLeft;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import lombok.Builder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.invocation.InvocationOnMock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class JiniaHideoutTest {
    private static final int JINIA = 32760;
    private static final int SIRRA = 32762;
    private static final int HIDEOUT = 7;
    /** Of the quests, which are made before the tests. */
    private static final Spawns SPAWNS = mock(Spawns.class);

    private static final Quests quests = new Quests();

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance instance = mock(Instance.class);
    private final InstanceWorld hideout = new InstanceWorld();
    private final InstanceWorld otherRun = new InstanceWorld();
    private final List<Integer> spawned = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private ScriptPlay play;
    private Npc jinia;
    private Player player;

    @BeforeEach
    void setUp() {
        final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
        statics.add(managers);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        doAnswer(this::rememberTheSpawn).when(SPAWNS).spawn(anyInt(), any(), eq(HIDEOUT));
        when(instance.getId()).thenReturn(HIDEOUT);
        WorldLoopExtension.runInPass(() -> hideout.setInstance(instance));
    }

    @AfterEach
    void close() {
        if (play != null) {
            play.close();
        }
        statics.forEach(MockedStatic::close);
    }

    private Object rememberTheSpawn(InvocationOnMock call) {
        final int npcId = call.getArgument(0);
        spawned.add(npcId);
        final Npc npc = mock(Npc.class);
        when(instance.getNpc(npcId)).thenReturn(npc);
        return npc;
    }

    private void meet(Script quest, int step, boolean inTheHideout, InstanceWorld belongsTo) {
        play = new ScriptPlay(quest);
        player = play.player();
        when(player.getObjectId()).thenReturn(1);
        jinia = play.npc(JINIA);
        play.startQuest(player, quest.name(), step);
        when(manager.getWorld(jinia)).thenReturn(inTheHideout ? hideout : null);
        when(manager.getPlayerWorld(player)).thenReturn(belongsTo);
        if (belongsTo != null) {
            WorldLoopExtension.runInPass(() -> belongsTo.addAllowed(player));
        }
    }

    private boolean belongsTo(InstanceWorld run) {
        return WorldLoopExtension.callInPass(() -> run.isAllowed(player));
    }

    /**
     * The last answer to Jinia.
     *
     * @param links none where the talk itself is the end
     * @param next the step after it
     */
    @Builder(toBuilder = true)
    private record End(Script quest, int step, List<String> links, String page, int next) {
        @Override
        public String toString() {
            return quest.name();
        }
    }

    static Stream<End> ends() {
        final Movements movements = mock(Movements.class);
        return Stream.of(
                End.builder()
                        .quest(new Q10284_AcquisitionOfDivineSword(quests, new Bag(), movements))
                        .step(2)
                        .links(List.of("32760-02c.html", "32760-03c.html", "32760-04c.html", "32760-07.html"))
                        .page("32760-07.html")
                        .next(3)
                        .build(),
                End.builder()
                        .quest(new Q10285_MeetingSirra(quests, new Bag(), movements, SPAWNS))
                        .step(6)
                        .links(List.of("32760-12.html"))
                        .page("32760-12.html")
                        .next(7)
                        .build(),
                End.builder()
                        .quest(new Q10286_ReunionWithSirra(quests, new Bag(), movements, SPAWNS))
                        .step(4)
                        .links(List.of("32760-07.html"))
                        .page("32760-07.html")
                        .next(5)
                        .build(),
                End.builder()
                        .quest(new Q10287_StoryOfThoseLeft(quests, new Bag(), movements))
                        .step(4)
                        .links(List.of())
                        .page("32760-05.html")
                        .next(5)
                        .build());
    }

    private void play(End end) {
        if (end.links().isEmpty()) {
            play.talk(player, jinia);
        }
        end.links().forEach(link -> play.click(player, jinia, link));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ends")
    void leave_shouldEndTheRunForThePlayer(End end) {
        meet(end.quest(), end.step(), true, hideout);
        assertThat(belongsTo(hideout)).isTrue();

        play(end);

        assertThat(play.pagesOf(player)).last().isEqualTo(end.page());
        assertThat(play.stepOf(player, end.quest().name())).isEqualTo(end.next());
        assertThat(belongsTo(hideout)).isFalse();
    }

    /** The player has left the hideout early, and it has closed. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("ends")
    void leave_shouldShowThePageToo_inTheOpenWorld(End end) {
        meet(end.quest(), end.step(), false, null);

        play(end);

        assertThat(play.pagesOf(player)).last().isEqualTo(end.page());
        assertThat(play.stepOf(player, end.quest().name())).isEqualTo(end.next());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ends")
    void leave_shouldNotTakeThePlayerOutOfAnotherRun(End end) {
        meet(end.quest(), end.step(), false, otherRun);

        play(end);

        assertThat(belongsTo(otherRun)).isTrue();
    }

    /**
     * Jinia calls for Sirra.
     *
     * @param greeting the page of a talk after that
     */
    @Builder(toBuilder = true)
    private record CallForSirra(Script quest, int step, String link, String greeting, boolean inTheHideout) {
        @Override
        public String toString() {
            return quest.name() + ", in the hideout: " + inTheHideout;
        }
    }

    static Stream<CallForSirra> callsForSirra() {
        final Movements movements = mock(Movements.class);
        final CallForSirra meeting = CallForSirra.builder()
                .quest(new Q10285_MeetingSirra(quests, new Bag(), movements, SPAWNS))
                .step(4)
                .link("32760-06.html")
                .greeting("32760-07.html")
                .build();
        final CallForSirra reunion = CallForSirra.builder()
                .quest(new Q10286_ReunionWithSirra(quests, new Bag(), movements, SPAWNS))
                .step(2)
                .link("32760-05.html")
                .greeting("32760-05.html")
                .build();
        return Stream.of(meeting, reunion)
                .flatMap(call -> Stream.of(
                        call.toBuilder().inTheHideout(true).build(),
                        call.toBuilder().inTheHideout(false).build()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("callsForSirra")
    void bringSirra_shouldBringHerOnce_andOnlyToTheHideout(CallForSirra call) {
        meet(call.quest(), call.step(), call.inTheHideout(), null);

        play.click(player, jinia, call.link());
        play.click(player, jinia, call.link());
        play.talk(player, jinia);

        assertThat(play.pagesOf(player)).containsExactly(call.link(), call.greeting());
        assertThat(spawned).isEqualTo(call.inTheHideout() ? List.of(SIRRA) : List.of());
        assertThat(play.stepOf(player, call.quest().name())).isEqualTo(call.step() + 1);
    }
}
