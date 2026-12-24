/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.model.TakenCertificates;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CertificatesTest {
    private static final int BOOK_HANDLE = 268_435_621;
    private static final Certificate CERTIFICATE = new Certificate(75, 1);

    @Test
    void cancel_shouldTakeTheBookOnRecord() {
        final UUID bookId = UUID.randomUUID();
        final PlayerInventory inventory = mock(PlayerInventory.class);
        final Item book = mock(Item.class);
        when(book.getObjectId()).thenReturn(BOOK_HANDLE);
        when(book.getCount()).thenReturn(1L);
        when(inventory.getItemByObjectId(BOOK_HANDLE)).thenReturn(book);
        when(inventory.destroyItem(any(), eq(book), anyLong(), any(), any())).thenReturn(book);
        final Player player = mock(Player.class);
        when(player.getInventory()).thenReturn(inventory);
        final IdManager ids = mock(IdManager.class);
        when(ids.findHandle(bookId)).thenReturn(OptionalInt.of(BOOK_HANDLE));
        final Npc npc = mock(Npc.class);

        final Map<Certificate, CertificateProof> left;
        try (MockedStatic<IdManager> idBridge = mockStatic(IdManager.class)) {
            idBridge.when(IdManager::getInstance).thenReturn(ids);
            left = WorldLoopExtension.callInPass(() -> {
                TakenCertificates.KEY.attach(
                        player, TakenCertificates.NONE.with(CERTIFICATE, new CertificateProof.Book(bookId)));
                Certificates.cancel(player, npc);
                return Certificates.of(player);
            });
        }

        verify(inventory).destroyItem(ItemProcessType.DESTROY, book, 1, player, npc);
        assertThat(left).isEmpty();
    }
}
