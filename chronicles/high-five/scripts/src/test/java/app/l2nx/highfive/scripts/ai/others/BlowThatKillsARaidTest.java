/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.others.BlackdaggerWing.BlackdaggerWing;
import app.l2nx.highfive.scripts.ai.others.BleedingFly.BleedingFly;
import app.l2nx.highfive.scripts.ai.others.CrimsonHatuOtis.CrimsonHatuOtis;
import app.l2nx.highfive.scripts.ai.others.DustRider.DustRider;
import app.l2nx.highfive.scripts.ai.others.EmeraldHorn.EmeraldHorn;
import app.l2nx.highfive.scripts.ai.others.MuscleBomber.MuscleBomber;
import app.l2nx.highfive.scripts.ai.others.ShadowSummoner.ShadowSummoner;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A script hears of the blow that kills when the NPC is dead already: the corpse stays where it fell, and is silent. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BlowThatKillsARaidTest {
    private static final int CRIMSON_HATU_OTIS = 18_558;

    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);

    @ParameterizedTest
    @ValueSource(ints = {25_718, 25_719, 25_720, 25_721, 25_722, 25_724})
    void raid_shouldBeFetchedHome_onlyWhileItLives(int raid) {
        try (ScriptPlay play = new ScriptPlay(scriptOf(raid))) {
            final Attackable npc = play.npc(raid);
            when(npc.getMaxHp()).thenReturn(100);
            when(npc.isDead()).thenReturn(true);
            play.attack(play.player(), npc, false);

            verifyNoInteractions(ai, movements, spawns);

            when(npc.isDead()).thenReturn(false);
            when(npc.getCurrentHp()).thenReturn(100.0);
            play.attack(play.player(), npc, false);

            verify(movements).fetchHome(any(), anyInt());
        }
    }

    private Script scriptOf(int raid) {
        return switch (raid) {
            case 25_718 -> new EmeraldHorn(ai, movements, ScriptPlay.timers());
            case 25_719 -> new DustRider(ai, movements);
            case 25_720 -> new BleedingFly(ai, movements, spawns, ScriptPlay.timers());
            case 25_721 -> new BlackdaggerWing(ai, movements, ScriptPlay.timers());
            case 25_722 -> new ShadowSummoner(ai, movements, spawns, ScriptPlay.timers());
            default -> new MuscleBomber(ai, movements, spawns, ScriptPlay.timers());
        };
    }

    /** It threatens at a part of its HP that the blow has gone past. */
    @Test
    void otis_shouldThreatenNobody_whenTheBlowKillsIt() {
        try (ScriptPlay play = new ScriptPlay(new CrimsonHatuOtis(mock(Casting.class), speech, ScriptPlay.timers()))) {
            final Attackable otis = play.npc(CRIMSON_HATU_OTIS);
            when(otis.getMaxHp()).thenReturn(100);
            play.attack(play.player(), otis, false);
            when(otis.isDead()).thenReturn(true);
            play.attack(play.player(), otis, false);

            verifyNoInteractions(speech);

            when(otis.isDead()).thenReturn(false);
            play.attack(play.player(), otis, false);

            verify(speech).say(any(), any());
        }
    }
}
