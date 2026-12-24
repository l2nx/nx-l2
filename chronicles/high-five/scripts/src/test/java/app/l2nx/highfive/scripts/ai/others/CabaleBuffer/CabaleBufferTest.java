/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.CabaleBuffer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** The second level, which a record may miss. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CabaleBufferTest {
    private static final int BLESSING_OF_FIGHTERS = 4364;
    private static final int CURSE_OF_FIGHTERS = 4361;
    private static final Duration LOOKS_AROUND = Duration.ofSeconds(3);

    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final RandomGenerator random = mock(RandomGenerator.class);
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player playerOfDawn;

    @BeforeEach
    void dawnLeads() {
        final SevenSigns sevenSigns = mock(SevenSigns.class);
        when(sevenSigns.getCabalHighestScore()).thenReturn(SevenSigns.CABAL_DAWN);
        when(sevenSigns.getPlayerCabal(anyInt())).thenReturn(SevenSigns.CABAL_DAWN);
        play = new ScriptPlay(new CabaleBuffer(ScriptPlay.timers(), neighbours, casting, speech, sevenSigns));
        playerOfDawn = play.player();
        doAnswer(call -> {
                    call.<Consumer<Player>>getArgument(3).accept(playerOfDawn);
                    return null;
                })
                .when(neighbours)
                .forEach(any(), anyInt(), eq(Player.class), any());
        // The cast brings the level at once.
        doAnswer(call -> {
                    final SkillHolder skill = call.getArgument(2);
                    stubLevel(skill.getSkillId(), skill.getSkillLevel());
                    return null;
                })
                .when(casting)
                .cast(any(), any(), any(SkillHolder.class));
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
    }

    @AfterEach
    void close() {
        clock.close();
        play.close();
    }

    @Test
    void secondLevel_shouldBeCast_andShoutedByTheLevelReached() {
        stubLevel(BLESSING_OF_FIGHTERS, 1);
        when(random.nextInt(100)).thenReturn(4);
        when(random.nextInt(10_000)).thenReturn(499);
        final Npc orator = play.npc(SevenSigns.ORATOR_NPC_ID);
        play.spawn(orator);

        play.pass(LOOKS_AROUND);

        verify(casting).cast(orator, playerOfDawn, new SkillHolder(BLESSING_OF_FIGHTERS, 2));
        verify(speech).say(orator, NpcStringId.S1_I_GIVE_YOU_THE_BLESSING_OF_PROPHECY, "Player");
    }

    @Test
    void secondLevel_shouldNotBeCast_whenTheDrawFails() {
        stubLevel(BLESSING_OF_FIGHTERS, 1);
        when(random.nextInt(100)).thenReturn(5);
        play.spawn(play.npc(SevenSigns.ORATOR_NPC_ID));

        play.pass(LOOKS_AROUND);

        verify(casting, never()).cast(any(), any(), any(SkillHolder.class));
        verifyNoInteractions(speech);
    }

    @Test
    void preacher_shouldCurseOnlyTheTrailingCabal() {
        stubLevel(CURSE_OF_FIGHTERS, 0);
        play.spawn(play.npc(SevenSigns.PREACHER_NPC_ID));

        play.pass(LOOKS_AROUND);

        verify(casting, never()).cast(any(), any(), any(SkillHolder.class));
    }

    private void stubLevel(int skillId, int level) {
        when(casting.levelOn(playerOfDawn, skillId)).thenReturn(level);
    }
}
