/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterSlotRow;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.repository.item.model.ItemAugmentation;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CharacterSummariesTest {
    private static final int SWORD = 2;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final PunishmentManager punishments = mock(PunishmentManager.class);
    private final CharacterSummaries summaries = new CharacterSummaries(registry, punishments);
    private final UUID characterId = EntityIds.next();
    private final UUID clanId = EntityIds.next();
    private final UUID swordId = EntityIds.next();
    private final ItemEntity sword = ItemEntity.builder()
            .id(swordId)
            .itemTemplateId(SWORD)
            .location(ItemLocation.PAPERDOLL)
            .locationSlot(Inventory.PAPERDOLL_RHAND)
            .enchantLevel(7)
            .build();

    private CharacterSubclass subclass(int classIndex, int classId) {
        return CharacterSubclass.builder()
                .id(new CharacterSubclass.Key(characterId, classIndex))
                .classId(classId)
                .exp(500)
                .sp(50)
                .level(40)
                .build();
    }

    @Nested
    class Summarize {
        @Test
        void summarize_shouldAllocateTheHandlesAndShowTheActiveSubclass() {
            final StoredCharacterSlot slot = StoredCharacterSlot.builder()
                    .character(CharacterSlotRow.builder()
                            .id(characterId)
                            .clanId(clanId)
                            .classId(12)
                            .baseClassId(10)
                            .level(80)
                            .build())
                    .paperdoll(List.of(sword.toBuilder()
                            .augmentation(new ItemAugmentation(77))
                            .build()))
                    .activeSubclass(subclass(1, 12))
                    .build();

            final CharacterSummary actual;
            try (MockedStatic<ItemData> itemData = mockStatic(ItemData.class)) {
                itemData.when(ItemData::getInstance).thenReturn(mock(ItemData.class));
                actual = WorldLoopExtension.callInPass(() -> summaries.summarize(slot));
            }

            assertThat(actual.objectId()).isEqualTo(registry.handleOf(characterId));
            assertThat(actual.clanId()).isEqualTo(registry.handleOf(clanId));
            assertThat(actual.level()).isEqualTo(40);
            assertThat(actual.exp()).isEqualTo(500);
            assertThat(actual.augmentationId()).isEqualTo(77);
            assertThat(actual.paperdoll()).hasSize(Inventory.PAPERDOLL_TOTALSLOTS);
            assertThat(actual.paperdoll().get(Inventory.PAPERDOLL_RHAND))
                    .isEqualTo(CharacterSummary.PaperdollSlot.builder()
                            .objectId(registry.handleOf(swordId))
                            .itemId(SWORD)
                            .enchantLevel(7)
                            .build());
            assertThat(actual.paperdollItemId(Inventory.PAPERDOLL_HEAD)).isZero();
        }

        @Test
        void summarize_shouldShowNoClan_whenTheCharacterHasNone() {
            final StoredCharacterSlot slot = StoredCharacterSlot.builder()
                    .character(CharacterSlotRow.builder().id(characterId).build())
                    .paperdoll(List.of())
                    .build();

            final CharacterSummary actual = WorldLoopExtension.callInPass(() -> summaries.summarize(slot));

            assertThat(actual.clanId()).isZero();
            assertThat(actual.augmentationId()).isZero();
        }

        @ParameterizedTest(name = "access level {0}, a ban in force {1}: shown as banned {2}")
        @CsvSource({"0, false, false", "0, true, true", "-1, false, true"})
        void summarize_shouldTellABannedCharacter(int accessLevel, boolean ban, boolean banned) {
            when(punishments.hasPunishment(
                            registry.handleOf(characterId), PunishmentAffect.CHARACTER, PunishmentType.BAN))
                    .thenReturn(ban);
            final StoredCharacterSlot slot = StoredCharacterSlot.builder()
                    .character(CharacterSlotRow.builder()
                            .id(characterId)
                            .accessLevel(accessLevel)
                            .build())
                    .paperdoll(List.of())
                    .build();

            assertThat(WorldLoopExtension.callInPass(() -> summaries.summarize(slot))
                            .banned())
                    .isEqualTo(banned);
        }
    }
}
