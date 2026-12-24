/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.MonumentOfHeroes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The list of weapons may stay open while its conditions go. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("OlympiadConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class MonumentOfHeroesTest {
    private static final int MONUMENT = 31690;
    private static final int INFINITY_BLADE = 6611;
    private static final int INFINITY_SHOOTER = 9390;

    private final Items items = mock(Items.class);
    private final boolean enabledBefore = OlympiadConfig.OLYMPIAD_ENABLED;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void aHero() {
        OlympiadConfig.OLYMPIAD_ENABLED = true;
        play = new ScriptPlay(new MonumentOfHeroes(items));
        player = play.player();
        WorldLoopExtension.runInPass(() -> Ranks.keep(player, false, true));
    }

    @AfterEach
    void restore() {
        play.close();
        OlympiadConfig.OLYMPIAD_ENABLED = enabledBefore;
    }

    @Test
    void weapon_shouldBeGiven_toAHeroWithoutOne() {
        play.click(player, MONUMENT, "6611");

        verify(items).give(player, INFINITY_BLADE, 1);
    }

    @Test
    void weapon_shouldNotBeGiven_toWhoIsNoHeroAnyMore() {
        WorldLoopExtension.runInPass(() -> Ranks.keep(player, false, false));

        play.click(player, MONUMENT, "6611");

        assertThat(play.pagesOf(player)).containsExactly("no_hero_weapon.htm");
        verify(items, never()).give(any(), anyInt(), anyLong());
    }

    @Test
    void weapon_shouldNotBeGiven_toAHeroWhoHasAnother() {
        when(items.has(player, INFINITY_SHOOTER)).thenReturn(true);

        play.click(player, MONUMENT, "6611");

        assertThat(play.pagesOf(player)).containsExactly("already_have_weapon.htm");
        verify(items, never()).give(any(), anyInt(), anyLong());
    }
}
