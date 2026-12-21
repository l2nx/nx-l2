/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.Validators;

import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.variables.PlayerVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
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
@ResourceLock("GeneralConfig")
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class SubClassSkillsTest {
    private static final int EMERGENT_CERTIFICATE = 10280;
    private static final int BOOK_HANDLE = 268_435_622;

    private boolean skillCheck;
    private byte subclasses;

    @BeforeEach
    void checkTheSkills() {
        skillCheck = GeneralConfig.SKILL_CHECK_ENABLE;
        GeneralConfig.SKILL_CHECK_ENABLE = true;
        subclasses = PlayerConfig.MAX_SUBCLASS;
        PlayerConfig.MAX_SUBCLASS = 1;
    }

    @AfterEach
    void restoreConfig() {
        GeneralConfig.SKILL_CHECK_ENABLE = skillCheck;
        PlayerConfig.MAX_SUBCLASS = subclasses;
    }

    @Nested
    class OnEnterWorld {
        @Test
        void onEnterWorld_shouldReportNothing_whenTheVariableNamesAHeldBook() {
            final UUID bookId = UUID.randomUUID();
            final Item book = mock(Item.class);
            when(book.getId()).thenReturn(EMERGENT_CERTIFICATE);
            when(book.getObjectId()).thenReturn(BOOK_HANDLE);
            when(book.getCount()).thenReturn(1L);
            final PlayerInventory inventory = mock(PlayerInventory.class);
            when(inventory.getItems()).thenReturn(List.of(book));
            final Player player = mock(Player.class);
            when(player.getInventory()).thenReturn(inventory);
            when(player.getAllSkills()).thenReturn(List.of());
            when(player.getQuestState("SubClassSkills")).thenReturn(mock(QuestState.class));
            final IdManager ids = mock(IdManager.class);
            when(ids.findHandle(bookId)).thenReturn(OptionalInt.of(BOOK_HANDLE));
            final SubClassSkills script = mock(SubClassSkills.class, CALLS_REAL_METHODS);

            try (MockedStatic<IdManager> idBridge = mockStatic(IdManager.class);
                    MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class)) {
                idBridge.when(IdManager::getInstance).thenReturn(ids);
                WorldLoopExtension.runInPass(() -> {
                    final PlayerVariables variables =
                            new PlayerVariables(UUID.randomUUID(), Map.of("EmergentAbility65-1", bookId.toString()));
                    when(player.getVariables()).thenReturn(variables);
                    script.onEnterWorld(player);
                });

                punishments.verifyNoInteractions();
            }
        }
    }
}
