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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.skill.Certificate;
import app.l2nx.highfive.skill.CertificateProof;
import app.l2nx.highfive.skill.Certificates;
import app.l2nx.highfive.skill.model.TakenCertificates;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SubclassCertificationTest {
    private static final int EMERGENT_CERTIFICATE = 10280;

    @Nested
    class OnEvent {
        @ParameterizedTest
        @ValueSource(ints = {1, 0})
        void onEvent_shouldGiveABookAndNoteIt_onceToASubclassAndNeverToTheMainClass(int classIndex) {
            final UUID bookId = UUID.randomUUID();
            final Item book = mock(Item.class);
            when(book.getPersistentId()).thenReturn(bookId);
            final PlayerInventory inventory = mock(PlayerInventory.class);
            when(inventory.addItem(eq(ItemProcessType.QUEST), eq(EMERGENT_CERTIFICATE), anyLong(), any(), any()))
                    .thenReturn(book);
            final Player player = mock(Player.class);
            when(player.getInventory()).thenReturn(inventory);
            when(player.getPort()).thenReturn(ClientPort.DETACHED);
            when(player.getLevel()).thenReturn(65);
            WorldLoopExtension.runInPass(() -> {
                PlayerClasses.setIndex(player, classIndex);
                TakenCertificates.KEY.attach(player, TakenCertificates.NONE);
            });
            final SubclassCertification script = mock(SubclassCertification.class, CALLS_REAL_METHODS);
            doReturn(mock(QuestState.class)).when(script).getQuestState(player, false);
            final ItemData items = mock(ItemData.class);
            when(items.getTemplate(anyInt())).thenReturn(mock(ItemTemplate.class));

            final Map<Certificate, CertificateProof> actual;
            try (MockedStatic<ItemData> itemBridge = mockStatic(ItemData.class)) {
                itemBridge.when(ItemData::getInstance).thenReturn(items);
                actual = WorldLoopExtension.callInPass(() -> {
                    script.onEvent("lvl65Emergent", mock(Npc.class), player);
                    script.onEvent("lvl65Emergent", mock(Npc.class), player);
                    return Certificates.of(player);
                });
            }

            assertThat(actual)
                    .isEqualTo(
                            classIndex == 0
                                    ? Map.of()
                                    : Map.of(new Certificate(65, 1), new CertificateProof.Book(bookId)));
            verify(inventory, times(classIndex)).addItem(any(), anyInt(), anyLong(), any(), any());
        }
    }
}
