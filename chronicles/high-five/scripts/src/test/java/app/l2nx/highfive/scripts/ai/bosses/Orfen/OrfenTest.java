/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Orfen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.bosses.StagedBosses;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;

@ResourceLock(WorldLoopExtension.LOCK)
class OrfenTest {
    private static final int ORFEN = 29_014;

    // A loop per test: she leaves her timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final StagedBosses bosses = new StagedBosses(() -> this.play);
    private ScriptPlay play;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Orfen(
                bosses.service,
                ScriptPlay.timers(),
                mock(Spawns.class),
                mock(NpcAi.class),
                mock(Movements.class),
                mock(Casting.class),
                mock(Speech.class)));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void death_shouldKeepHerAway_butNotThatOfASecondOne_thatAGameMasterHasPutUp() {
        play.start();

        play.die(play.npc(ORFEN));
        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        play.die(bosses.came.getFirst());

        assertThat(bosses.status).isEqualTo(BossStatus.DEAD);
    }
}
