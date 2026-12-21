/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.SubclassCertification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.variables.PlayerVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SubclassCertificationTest {
    private static final int EMERGENT_CERTIFICATE = 10280;
    private static final int BOOK_HANDLE = 268_435_620;

    @Nested
    class OnEvent {
        @Test
        void onEvent_shouldStoreTheIdOfTheBook_whenACertificateIsObtained() {
            final UUID bookId = UUID.randomUUID();
            final Item book = mock(Item.class);
            when(book.getObjectId()).thenReturn(BOOK_HANDLE);
            final PlayerInventory inventory = mock(PlayerInventory.class);
            when(inventory.addItem(eq(ItemProcessType.QUEST), eq(EMERGENT_CERTIFICATE), anyLong(), any(), any()))
                    .thenReturn(book);
            final Player player = mock(Player.class);
            when(player.getInventory()).thenReturn(inventory);
            when(player.getLevel()).thenReturn(65);
            when(player.getClassIndex()).thenReturn(1);
            final SubclassCertification script = mock(SubclassCertification.class, CALLS_REAL_METHODS);
            doReturn(mock(QuestState.class)).when(script).getQuestState(player, false);
            final IdManager ids = mock(IdManager.class);
            when(ids.idOf(BOOK_HANDLE)).thenReturn(bookId);
            final ItemData items = mock(ItemData.class);
            when(items.getTemplate(anyInt())).thenReturn(mock(ItemTemplate.class));

            final String actual;
            try (MockedStatic<IdManager> idBridge = mockStatic(IdManager.class);
                    MockedStatic<ItemData> itemBridge = mockStatic(ItemData.class)) {
                idBridge.when(IdManager::getInstance).thenReturn(ids);
                itemBridge.when(ItemData::getInstance).thenReturn(items);
                actual = WorldLoopExtension.callInPass(() -> {
                    final PlayerVariables variables = new PlayerVariables(UUID.randomUUID(), Map.of());
                    when(player.getVariables()).thenReturn(variables);
                    script.onEvent("lvl65Emergent", mock(Npc.class), player);
                    return variables.getString("EmergentAbility65-1", null);
                });
            }

            assertThat(actual).isEqualTo(bookId.toString());
        }
    }
}
