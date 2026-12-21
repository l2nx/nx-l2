/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.residence.CastleDoorUpgradeRepository;
import app.l2nx.highfive.repository.residence.CastleFunctionRepository;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CastleManagerTest {
    private static final int CASTLE_ID = 3;
    private static final int GIRAN_CIRCLET = 6839;
    private static final int MEMBER_ID = 268_435_470;

    private final ItemRepository items = mock(ItemRepository.class);
    private final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
    private final CastleManager manager = new CastleManager(
            mock(CastleStateRepository.class),
            mock(CastleFunctionRepository.class),
            mock(CastleDoorUpgradeRepository.class),
            items,
            mock(JdbcAggregateOperations.class),
            persistence);

    @Nested
    class RemoveCirclet {
        @Test
        void removeCirclet_shouldDeleteTheCircletRowsAsAWriteOfTheMember_whenTheMemberIsAbsent() {
            final ClanMember member = mock(ClanMember.class);
            when(member.getObjectId()).thenReturn(MEMBER_ID);
            @SuppressWarnings("unchecked")
            final ArgumentCaptor<Consumer<UUID>> absent = ArgumentCaptor.forClass(Consumer.class);

            WorldLoopExtension.runInPass(() -> manager.removeCirclet(member, CASTLE_ID));
            verify(persistence).applyToCharacter(eq(MEMBER_ID), any(), absent.capture());
            final UUID memberId = EntityIds.next();
            absent.getValue().accept(memberId);

            verify(items).deleteByOwner(memberId, GIRAN_CIRCLET);
        }
    }
}
