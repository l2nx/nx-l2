/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.ArenaManager;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ArenaManagerTest {
    private static final int MANAGER = 31225;
    private static final Duration UNTIL_THE_RECOVERY = Duration.ofSeconds(2);

    private final Items items = mock(Items.class);
    private final Casting casting = mock(Casting.class);
    private ScriptPlay play;
    private Player player;
    private Npc manager;

    @BeforeEach
    void aPlayerWithAdena() {
        play = new ScriptPlay(new ArenaManager(items, ScriptPlay.timers(), casting));
        player = play.player();
        manager = play.npc(MANAGER);
        when(items.take(any(), anyInt(), anyLong())).thenReturn(true);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
    }

    @AfterEach
    void closePlay() {
        play.close();
    }

    @Test
    void recovery_shouldComeOnce_whenItIsPaidTwiceInAHurry() {
        play.click(player, manager, "CPrecovery");
        play.click(player, manager, "CPrecovery");
        play.pass(UNTIL_THE_RECOVERY);

        verify(casting).cast(any(), any(), any(SkillHolder.class));
    }

    @Test
    void recovery_shouldComeAgain_whenTheManagerVanishedBeforeTheLastOne() {
        play.click(player, manager, "CPrecovery");
        WorldLoopExtension.runInPass(() -> Lives.end(manager));
        play.pass(UNTIL_THE_RECOVERY);
        verify(casting, never()).cast(any(), any(), any(SkillHolder.class));

        play.click(player, manager, "CPrecovery");
        play.pass(UNTIL_THE_RECOVERY);

        verify(casting, times(1)).cast(any(), any(), any(SkillHolder.class));
    }
}
