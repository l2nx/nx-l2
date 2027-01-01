/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.MithrilMine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class MithrilMineTest {
    private static final int KEGOR = 18846;
    private static final int MILLIPEDE = 22766;
    private static final int TARUN = 32654;
    private static final int POTION = 15514;
    private static final int MINE = 300_001;
    private static final int ENTERED = 4;
    private static final int PROTECTING = 5;
    private static final int SAFE = 6;

    private final Bag bag = new Bag().with(POTION, 1);
    private final Quests quests = mock(Quests.class);
    private final QuestProgress sword = mock(QuestProgress.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance reflection = mock(Instance.class);
    private final Life life = Lives.begin();
    private final List<Attackable> raiders = new ArrayList<>();
    private MockedStatic<InstanceManager> instances;
    private ScriptPlay play;
    private Player player;
    private Attackable kegor;

    @BeforeEach
    void setUp() {
        when(manager.getInstance(MINE)).thenReturn(reflection);
        when(manager.getWorld(MINE)).thenReturn(mock(InstanceWorld.class));
        when(reflection.getTemplateId()).thenReturn(138);
        when(manager.lifeOf(MINE)).thenReturn(life);
        instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);

        play = new ScriptPlay(new MithrilMine(
                new Reflections(),
                quests,
                bag,
                ScriptPlay.timers(),
                spawns,
                mock(NpcAi.class),
                mock(Movements.class),
                casting,
                speech));
        player = play.player();
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        when(quests.of(any(), any())).thenReturn(sword);
        at(ENTERED);
        kegor = inside(KEGOR);
        when(kegor.isInsideRadius3D(eq(player), anyInt())).thenReturn(true);
        when(reflection.getNpc(KEGOR)).thenReturn(kegor);
        when(spawns.spawn(eq(MILLIPEDE), any(), eq(MINE))).thenAnswer(_ -> {
            final Attackable raider = inside(MILLIPEDE);
            when(raider.getObjectId()).thenReturn(500 + raiders.size());
            raiders.add(raider);
            return raider;
        });
    }

    @AfterEach
    void tearDown() {
        play.close();
        instances.close();
    }

    @Test
    void entry_shouldLeadIntoANewMine_withAPotion() {
        bag.take(player, POTION, 1);
        when(manager.createDynamicInstance(138)).thenReturn(reflection);
        when(reflection.getId()).thenReturn(MINE);

        play.talk(player, TARUN);

        assertThat(bag.content()).containsEntry(POTION, 1L);
        verify(sword).advanceTo(ENTERED);
        verify(player).teleToLocation(any(ILocational.class), eq(MINE), eq(0));
    }

    @Test
    void entry_shouldBeRefused_toAPlayerWhoDoesNotLookForKegor() {
        at(SAFE);

        play.talk(player, TARUN);

        verify(manager, never()).createDynamicInstance(anyInt());
        verify(sword, never()).advanceTo(anyInt());
    }

    @Test
    void potion_shouldBringTheRaiders_andTheBlessings() {
        play.talk(player, kegor);

        play.pass(Duration.ofSeconds(3));
        assertThat(raiders).hasSize(5);
        play.pass(Duration.ofMillis(500));
        play.pass(Duration.ofSeconds(30));

        verify(casting, times(2)).cast(eq(kegor), eq(player), any());
        verify(sword).advanceTo(PROTECTING);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void potion_shouldBeGivenOnce() {
        play.talk(player, kegor);
        bag.with(POTION, 1);
        play.talk(player, kegor);

        assertThat(play.pagesOf(player)).containsExactly("18846-02.html");
        assertThat(bag.content()).containsKey(POTION);
    }

    @Test
    void kegor_shouldBeSafe_whenAllRaidersAreDead() {
        bringRaiders();

        raiders.forEach(raider -> play.kill(player, raider));

        verify(sword).advanceTo(SAFE);
        play.pass(Duration.ofSeconds(3));
        verify(reflection).setDuration(3_000);
    }

    @Test
    void blessings_shouldStop_whenKegorIsSafe() {
        bringRaiders();
        raiders.forEach(raider -> play.kill(player, raider));

        play.pass(Duration.ofMinutes(1));

        verify(casting, never()).cast(any(), any(), any());
    }

    @Test
    void otherMillipedes_shouldNotCount() {
        bringRaiders();

        raiders.subList(0, 4).forEach(raider -> play.kill(player, raider));
        play.kill(player, inside(MILLIPEDE));

        verify(sword, never()).advanceTo(SAFE);
    }

    @Test
    void kill_shouldNotReachTheScript_outsideTheMine() {
        play.kill(player, play.npc(KEGOR));

        verify(reflection, never()).setDuration(anyInt());
    }

    @Test
    void death_shouldEndTheVisit() {
        play.kill(player, kegor);

        verify(reflection).setDuration(1_000);
    }

    @ParameterizedTest(name = "his body is gone: {0}")
    @ValueSource(booleans = {false, true})
    void kegor_shouldNotBeSafe_whenTheLastRaiderDiesAfterHim(boolean bodyGone) {
        bringRaiders();
        when(kegor.isDead()).thenReturn(true);
        play.kill(player, kegor);
        if (bodyGone) {
            WorldLoopExtension.runInPass(() -> Lives.end(kegor));
            when(reflection.getNpc(KEGOR)).thenReturn(null);
        }
        clearInvocations(speech);

        raiders.forEach(raider -> play.kill(player, raider));
        play.pass(Duration.ofSeconds(3));

        verify(sword, never()).advanceTo(SAFE);
        verifyNoInteractions(speech);
    }

    @Test
    void timers_shouldEnd_withTheReflection() {
        play.talk(player, kegor);
        WorldLoopExtension.runInPass(() -> Lives.end(kegor));

        play.pass(Duration.ofMinutes(1));

        assertThat(raiders).isEmpty();
        verify(casting, never()).cast(any(), any(), any());
    }

    private void bringRaiders() {
        play.talk(player, kegor);
        play.pass(Duration.ofSeconds(3));
    }

    private Attackable inside(int npcId) {
        final Attackable npc = play.npc(npcId);
        when(npc.getInstanceId()).thenReturn(MINE);
        return npc;
    }

    /** At one of the steps that look for Kegor, or past them. */
    private void at(int step) {
        when(sword.isAtStep(3, 4, 5)).thenReturn(step != SAFE);
        when(sword.isAtStep(SAFE)).thenReturn(step == SAFE);
    }
}
