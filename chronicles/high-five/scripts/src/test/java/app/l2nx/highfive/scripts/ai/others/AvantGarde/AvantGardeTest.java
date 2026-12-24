/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.AvantGarde;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.variables.PlayerVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerclass.Subclass;
import app.l2nx.highfive.skill.SkillLearning;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class AvantGardeTest {
    private static final int BOOK_HANDLE = 268_435_621;
    private static final String BOOK_VARIABLE = "ClassAbility75-1";

    private byte subclasses;

    @BeforeEach
    void allowOneSubclass() {
        subclasses = PlayerConfig.MAX_SUBCLASS;
        PlayerConfig.MAX_SUBCLASS = 1;
    }

    @AfterEach
    void restoreSubclasses() {
        PlayerConfig.MAX_SUBCLASS = subclasses;
    }

    @Nested
    class LearnSubClassSkill {
        @Test
        void onEvent_shouldOnlySendThePlayerAway_beforeTheQuest() {
            final PlayerInventory inventory = mock(PlayerInventory.class);
            when(inventory.getItemByItemId(anyInt())).thenReturn(mock(Item.class));
            final Player player = mock(Player.class);
            when(player.getInventory()).thenReturn(inventory);
            final SkillLearning learning = mock(SkillLearning.class);
            final AvantGarde script = mock(AvantGarde.class, CALLS_REAL_METHODS);

            final String page;
            try (MockedStatic<SkillLearning> bridge = mockStatic(SkillLearning.class)) {
                bridge.when(SkillLearning::getInstance).thenReturn(learning);
                page = WorldLoopExtension.callInPass(
                        () -> script.onEvent("LearnSubClassSkill", mock(Npc.class), player));
            }

            assertThat(page).isEqualTo("32323-04.html");
            verifyNoInteractions(learning);
        }
    }

    @Nested
    class CancelCertification {
        @Test
        void onEvent_shouldTakeTheBookTheVariableNames_whenTheCertificationIsCancelled() {
            final UUID bookId = UUID.randomUUID();
            final PlayerInventory inventory = mock(PlayerInventory.class);
            final Item book = mock(Item.class);
            when(book.getObjectId()).thenReturn(BOOK_HANDLE);
            when(book.getCount()).thenReturn(1L);
            when(inventory.getItemByObjectId(BOOK_HANDLE)).thenReturn(book);
            when(inventory.destroyItem(any(), eq(book), anyLong(), any(), any()))
                    .thenReturn(book);
            final Player player = mock(Player.class);
            when(player.getInventory()).thenReturn(inventory);
            WorldLoopExtension.runInPass(() -> PlayerClasses.put(player, mock(Subclass.class)));
            when(player.getQuestState("SubClassSkills")).thenReturn(mock(QuestState.class));
            final IdManager ids = mock(IdManager.class);
            when(ids.findHandle(bookId)).thenReturn(OptionalInt.of(BOOK_HANDLE));
            final Npc npc = mock(Npc.class);
            final AvantGarde script = mock(AvantGarde.class, CALLS_REAL_METHODS);

            final String actual;
            try (MockedStatic<IdManager> idBridge = mockStatic(IdManager.class)) {
                idBridge.when(IdManager::getInstance).thenReturn(ids);
                actual = WorldLoopExtension.callInPass(() -> {
                    final PlayerVariables variables =
                            new PlayerVariables(UUID.randomUUID(), Map.of(BOOK_VARIABLE, bookId.toString()));
                    when(player.getVariables()).thenReturn(variables);
                    script.onEvent("CancelCertification", npc, player);
                    return variables.getString(BOOK_VARIABLE);
                });
            }

            verify(inventory).destroyItem(ItemProcessType.DESTROY, book, 1, player, npc);
            assertThat(actual).isEqualTo("0");
        }

        @Test
        void onEvent_shouldLeaveTheBooks_whenThereIsNothingToCancel() {
            final PlayerInventory inventory = mock(PlayerInventory.class);
            final Item book = mock(Item.class);
            when(book.getObjectId()).thenReturn(BOOK_HANDLE);
            when(book.getCount()).thenReturn(1L);
            when(inventory.getItemByItemId(anyInt())).thenReturn(book);
            when(inventory.getItemByObjectId(BOOK_HANDLE)).thenReturn(book);
            when(inventory.destroyItem(any(), eq(book), anyLong(), any(), any()))
                    .thenReturn(book);
            final Player player = mock(Player.class);
            when(player.getInventory()).thenReturn(inventory);
            WorldLoopExtension.runInPass(() -> PlayerClasses.put(player, mock(Subclass.class)));
            when(player.getQuestState("SubClassSkills")).thenReturn(mock(QuestState.class));
            final AvantGarde script = mock(AvantGarde.class, CALLS_REAL_METHODS);

            final String page = WorldLoopExtension.callInPass(() -> {
                final PlayerVariables variables = new PlayerVariables(UUID.randomUUID(), Map.of());
                when(player.getVariables()).thenReturn(variables);
                return script.onEvent("CancelCertification", mock(Npc.class), player);
            });

            assertThat(page).isEqualTo("32323-10no.html");
            verify(inventory, never()).destroyItem(any(), any(Item.class), anyLong(), any(), any());
        }
    }
}
