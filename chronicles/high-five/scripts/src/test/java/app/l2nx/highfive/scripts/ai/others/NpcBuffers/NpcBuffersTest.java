/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.NpcBuffers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSpawn;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NpcBuffersTest {
    private static final int TOTEM_OF_BODY = 143;
    private static final Duration PERIOD = Duration.ofSeconds(5);

    private final Casting casting = mock(Casting.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final Spawns spawns = mock(Spawns.class);
    private MockedStatic<SkillData> skills;
    private ScriptPlay play;
    private Player owner;
    private Npc totem;

    @BeforeEach
    void aTotemWithItsOwnerBeside() {
        final SkillData data = mock(SkillData.class);
        when(data.getSkill(anyInt(), anyInt())).thenReturn(mock(Skill.class));
        skills = mockStatic(SkillData.class);
        skills.when(SkillData::getInstance).thenReturn(data);
        play = new ScriptPlay(new NpcBuffers(ScriptPlay.timers(), neighbours, mock(Parties.class), casting, spawns));
        owner = play.player();
        totem = play.npc(TOTEM_OF_BODY);
        when(neighbours.canSee(totem, owner)).thenReturn(true);
        doAnswer(call -> {
                    call.<Consumer<Creature>>getArgument(3).accept(owner);
                    return null;
                })
                .when(neighbours)
                .forEach(eq(totem), anyInt(), eq(Creature.class), any());
    }

    @AfterEach
    void close() {
        play.close();
        skills.close();
    }

    @Test
    void buff_shouldComeAtOnceAndEachPeriod_whenTheSummonerIsKnownOnlyAfterTheSpawn() {
        // In one go, as the effect does that puts the totem up.
        WorldLoopExtension.runInPass(() -> {
            totem.getTemplate()
                    .getListeners(EventType.ON_NPC_SPAWN)
                    .forEach(listener -> listener.executeEvent(new OnNpcSpawn(totem), null));
            when(totem.getSummoner()).thenReturn(owner);
        });

        play.pass(Duration.ZERO);
        assertBuffs(1);
        play.pass(PERIOD);
        assertBuffs(2);
    }

    @Test
    void buff_shouldEndForGood_whenTheTotemIsDead() {
        summonTotem();
        when(totem.isDead()).thenReturn(true);
        play.pass(PERIOD);
        when(totem.isDead()).thenReturn(false);

        play.pass(PERIOD);

        assertBuffs(1);
    }

    @Test
    void buff_shouldEndForGood_whenNobodyHasSummonedTheTotem() {
        play.spawn(totem);
        play.pass(Duration.ZERO);
        when(totem.getSummoner()).thenReturn(owner);

        play.pass(PERIOD);

        verify(casting, never()).strikeEach(any(), any());
    }

    @Test
    void buff_shouldEnd_whenTheTotemIsGone() {
        summonTotem();
        WorldLoopExtension.runInPass(() -> Lives.end(totem));

        play.pass(PERIOD);

        assertBuffs(1);
    }

    @Test
    void totem_shouldVanish_whenItsSummonerLeavesTheGame() {
        WorldLoopExtension.runInPass(() -> Lives.begin(owner));
        summonTotem();

        WorldLoopExtension.runInPass(() -> Lives.end(owner));

        verify(spawns).despawn(totem);
    }

    @Test
    void buff_shouldNotGoThroughAWall() {
        when(neighbours.canSee(totem, owner)).thenReturn(false);
        when(totem.getSummoner()).thenReturn(owner);
        play.spawn(totem);
        play.pass(Duration.ZERO);

        verify(casting).strikeEach(eq(List.of()), any());
    }

    private void summonTotem() {
        when(totem.getSummoner()).thenReturn(owner);
        play.spawn(totem);
        play.pass(Duration.ZERO);
        assertBuffs(1);
    }

    private void assertBuffs(int count) {
        verify(casting, times(count)).strikeEach(eq(List.of(owner)), any(SkillHolder.class));
    }
}
