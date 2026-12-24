/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScriptEventsTest {
    private static final int CHEF = 18_908;
    private static final int LEADER = 22_786;
    private static final int STRANGER = 20_001;
    private static final int RADIUS = 600;

    private final ScriptEvents events = ScriptEventsFixture.events();
    private final List<String> heard = new ArrayList<>();
    private final Npc chef = npc(1, CHEF);
    private final Npc second = npc(30, LEADER);
    private final Npc first = npc(20, LEADER);
    private final Npc stranger = npc(10, STRANGER);
    private MockedStatic<World> world;

    private record Dinner(int servings) implements ScriptEvent {}

    private record Alarm() implements ScriptEvent {}

    @BeforeEach
    void theyStandTogether() {
        world = mockStatic(World.class);
        standAround(chef, second, stranger, first);
    }

    @AfterEach
    void closeWorld() {
        world.close();
    }

    private void standAround(Npc sender, Npc... around) {
        world.when(() -> World.forEachVisibleObjectInRange(eq(sender), eq(Npc.class), eq(RADIUS), any()))
                .thenAnswer(call -> {
                    List.of(around).forEach(call.<Consumer<Npc>>getArgument(3));
                    return null;
                });
    }

    private Npc npc(int handle, int id) {
        final Npc npc = mock(Npc.class);
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getId()).thenReturn(id);
        when(npc.isSpawned()).thenReturn(true);
        return npc;
    }

    private void isInTheWorld(Npc... npcs) {
        for (Npc npc : npcs) {
            final int handle = WorldLoopExtension.callInPass(npc::getObjectId);
            world.when(() -> World.findObject(handle)).thenReturn(npc);
        }
    }

    private void listen(int npcId) {
        events.listen(
                Dinner.class,
                npcId,
                told -> heard.add(told.npc().getObjectId() + " hears of " + ((Dinner) told.event()).servings()
                        + told.sender().map(_ -> "").orElse(", nobody there")));
    }

    @Test
    void event_shouldBeHeardInTheNextPass_byWhoListens_inTheOrderOfTheirHandles() {
        listen(LEADER);
        isInTheWorld(chef, first, second, stranger);

        WorldLoopExtension.runInPass(() -> {
            events.send(chef, RADIUS, new Dinner(1));
            events.send(chef, RADIUS, new Dinner(2));
            heard.add("sent");
        });
        WorldLoopExtension.passAfter(Duration.ZERO);

        assertThat(heard).containsExactly("sent", "20 hears of 1", "30 hears of 1", "20 hears of 2", "30 hears of 2");
    }

    @Test
    void event_shouldLookForNobody_whenNoScriptListensToItsType() {
        listen(LEADER);

        WorldLoopExtension.runInPass(() -> events.send(chef, RADIUS, new Alarm()));

        world.verifyNoInteractions();
    }

    private enum Meanwhile {
        DIES,
        LEAVES_THE_WORLD,
        IS_DELETED,
        ENTERS_A_REFLECTION
    }

    @ParameterizedTest
    @EnumSource(Meanwhile.class)
    void event_shouldNotBeHeard_byWhoIsNotThereAnyMore(Meanwhile what) {
        listen(LEADER);
        isInTheWorld(chef, first, second);

        WorldLoopExtension.runInPass(() -> {
            events.send(chef, RADIUS, new Dinner(1));
            switch (what) {
                case DIES -> when(first.isDead()).thenReturn(true);
                case LEAVES_THE_WORLD -> when(first.isSpawned()).thenReturn(false);
                case IS_DELETED -> world.when(() -> World.findObject(20)).thenReturn(null);
                case ENTERS_A_REFLECTION -> when(first.getInstanceId()).thenReturn(300_001);
            }
        });
        WorldLoopExtension.passAfter(Duration.ZERO);

        assertThat(heard).containsExactly("30 hears of 1");
    }

    @Test
    void sender_shouldBeEmpty_whenItIsGoneByThen() {
        listen(LEADER);
        isInTheWorld(first, second);

        WorldLoopExtension.runInPass(() -> events.send(chef, RADIUS, new Dinner(1)));
        WorldLoopExtension.passAfter(Duration.ZERO);

        assertThat(heard).containsExactly("20 hears of 1, nobody there", "30 hears of 1, nobody there");
    }

    @Test
    void answer_shouldWaitForTheStep_alsoWhenAnotherIsHeardMeanwhile() {
        standAround(chef, first);
        standAround(first, chef);
        isInTheWorld(chef, first);
        events.listen(Dinner.class, LEADER, told -> events.send(told.npc(), RADIUS, new Alarm()));
        events.listen(Alarm.class, CHEF, _ -> heard.add("answer"));

        WorldLoopExtension.runInPass(() -> events.send(chef, RADIUS, new Dinner(1)));
        WorldLoopExtension.passAfter(Duration.ZERO);
        WorldLoopExtension.runInPass(() -> events.send(chef, RADIUS, new Dinner(2)));
        WorldLoopExtension.passAfter(Duration.ZERO);
        assertThat(heard).isEmpty();

        WorldLoopExtension.passAfter(ScriptEventsFixture.STEP_OF_THE_NPCS);
        assertThat(heard).containsExactly("answer", "answer");
    }

    /** Each answers the other for ever: one step of the NPCs is one answer, whatever passes run meanwhile. */
    @Test
    void answer_shouldComeWithTheNextStepOfTheNpcs() {
        standAround(chef, first);
        standAround(first, chef);
        isInTheWorld(chef, first);
        for (int npcId : new int[] {CHEF, LEADER}) {
            events.listen(Dinner.class, npcId, told -> {
                heard.add(Integer.toString(told.npc().getObjectId()));
                events.send(told.npc(), RADIUS, told.event());
            });
        }

        WorldLoopExtension.runInPass(() -> events.send(chef, RADIUS, new Dinner(1)));
        for (int pass = 0; pass < 20; pass++) {
            WorldLoopExtension.passAfter(Duration.ZERO);
        }
        assertThat(heard).containsExactly("20");

        for (int step = 0; step < 3; step++) {
            WorldLoopExtension.passAfter(ScriptEventsFixture.STEP_OF_THE_NPCS);
        }
        assertThat(heard).containsExactly("20", "1", "20", "1");
    }
}
