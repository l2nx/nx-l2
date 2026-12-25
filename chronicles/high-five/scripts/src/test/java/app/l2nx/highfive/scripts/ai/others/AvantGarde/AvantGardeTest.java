/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.AvantGarde;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerclass.Subclass;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.model.TakenCertificates;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.SKILL_LEARNING")
@ResourceLock(WorldLoopExtension.LOCK)
class AvantGardeTest {
    private static final int AVANT_GARDE = 32323;

    private final SkillLearning learning = mock(SkillLearning.class);
    private final Item book = mock(Item.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void aPlayerWithABook() {
        play = new ScriptPlay(new AvantGarde(new Items(), mock(Multisells.class), learning));
        player = play.player();
        when(player.getInventory().getItemByItemId(anyInt())).thenReturn(book);
    }

    @AfterEach
    void closePlay() {
        play.close();
    }

    @Test
    void learnSubClassSkill_shouldOnlySendThePlayerAway_beforeTheQuest() {
        play.click(player, AVANT_GARDE, "LearnSubClassSkill");

        assertThat(play.pagesOf(player)).containsExactly("32323-04.html");
        verifyNoInteractions(learning);
    }

    @Test
    void cancelCertification_shouldLeaveTheBooks_whenThereIsNothingToCancel() {
        WorldLoopExtension.runInPass(() -> {
            PlayerClasses.put(player, mock(Subclass.class));
            TakenCertificates.KEY.attach(player, TakenCertificates.NONE);
        });
        when(player.getAdena()).thenReturn(GameSettings.SKILL_LEARNING.get().certificateReset());

        play.click(player, AVANT_GARDE, "CancelCertification");

        assertThat(play.pagesOf(player)).containsExactly("32323-10no.html");
        verify(player.getInventory(), never()).destroyItem(any(), any(Item.class), anyLong(), any(), any());
    }
}
