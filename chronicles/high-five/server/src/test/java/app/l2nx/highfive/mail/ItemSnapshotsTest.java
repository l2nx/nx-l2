/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.item.Augmentation;
import app.l2nx.engine.core.item.Elements;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.options.EnchantOptions;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemRow;
import app.l2nx.highfive.util.StatSet;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ItemSnapshotsTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int SWORD_ID = 20_000_060;
    private static final int SHIELD_ID = 20_000_061;
    private static final Instant EXPIRES_AT = Instant.parse("2027-01-15T09:00:00Z");
    // The second option sits in the high half with its top bit set, so only an unsigned shift reads it back.
    private static final int OPTION_1 = 0x3E80;
    private static final int OPTION_2 = 0x9C41;

    private final Map<Integer, ItemTemplate> templates = Map.of(
            SWORD_ID, new Weapon(stats(SWORD_ID)),
            SHIELD_ID, new Armor(stats(SHIELD_ID)));
    private final EnchantItemOptionsData enchantOptions = mock(EnchantItemOptionsData.class);
    private MockedStatic<ItemData> itemData;
    private MockedStatic<EnchantItemOptionsData> enchantOptionsData;
    private MockedStatic<OptionData> optionData;

    @BeforeEach
    void bindStaticData() {
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(anyInt())).thenAnswer(call -> templates.get(call.<Integer>getArgument(0)));
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(data);
        enchantOptionsData = mockStatic(EnchantItemOptionsData.class);
        enchantOptionsData.when(EnchantItemOptionsData::getInstance).thenReturn(enchantOptions);
        optionData = mockStatic(OptionData.class);
        optionData.when(OptionData::getInstance).thenReturn(mock(OptionData.class));
    }

    @AfterEach
    void releaseStaticData() {
        itemData.close();
        enchantOptionsData.close();
        optionData.close();
    }

    @Nested
    class Of {
        @Test
        void of_shouldCaptureEnchantAugmentationAttackElementOptionsManaAndTimeLimit() {
            final EnchantOptions options = new EnchantOptions(7);
            options.setOption((byte) 0, 101);
            options.setOption((byte) 1, 102);
            options.setOption((byte) 2, 103);
            when(enchantOptions.getOptions(SWORD_ID, 7)).thenReturn(options);
            final ItemRow row = row(SWORD_ID).toBuilder()
                    .enchantLevel(7)
                    .customType1(1)
                    .customType2(2)
                    .mana(30)
                    .expiresAt(EXPIRES_AT)
                    .build();

            final AttachmentSnapshot actual =
                    snapshot(row, (OPTION_2 << 16) | OPTION_1, List.of(elemental(Elementals.FIRE, 150)), 3, 1);

            assertThat(actual)
                    .isEqualTo(AttachmentSnapshot.builder()
                            .slot(3)
                            .itemTemplateId(SWORD_ID)
                            .count(1)
                            .enchantLevel(7)
                            .customType1(1)
                            .customType2(2)
                            .manaLeft(30)
                            .itemExpiresAt(EXPIRES_AT)
                            .augmentation(new Augmentation(OPTION_1, OPTION_2))
                            .elements(Elements.builder()
                                    .attackElement((int) Elementals.FIRE)
                                    .attackElementPower(150)
                                    .build())
                            .enchantOptions(List.of(101, 102, 103))
                            .build());
        }

        @Test
        void of_shouldCaptureTheDefenceElements_ofAnArmor() {
            final AttachmentSnapshot actual = snapshot(
                    row(SHIELD_ID),
                    null,
                    List.of(elemental(Elementals.WATER, 30), elemental(Elementals.DARK, 12)),
                    0,
                    1);

            assertThat(actual.elements())
                    .isEqualTo(Elements.builder().water(30).dark(12).build());
        }

        @Test
        void of_shouldLeaveOutWhatTheItemDoesNotHave() {
            final AttachmentSnapshot actual = snapshot(row(SWORD_ID), null, List.of(), 0, 1);

            assertThat(actual)
                    .isEqualTo(AttachmentSnapshot.builder()
                            .slot(0)
                            .itemTemplateId(SWORD_ID)
                            .count(1)
                            .enchantOptions(List.of())
                            .build());
        }
    }

    private static AttachmentSnapshot snapshot(
            ItemRow row, Integer augmentationId, List<ItemElemental> elementals, int slot, long count) {
        final ItemRow stored = row.toBuilder()
                .ownerId(1)
                .augmentationId(augmentationId)
                .elementals(Set.copyOf(elementals))
                .build();
        return WorldLoopExtension.callInPass(() -> ItemSnapshots.of(Item.restore(0x1000_0001, stored, 0), slot, count));
    }

    private static ItemRow row(int itemTemplateId) {
        return ItemRow.builder()
                .itemTemplateId(itemTemplateId)
                .count(1)
                .location(ItemLocation.INVENTORY)
                .mana(-1)
                .build();
    }

    private static ItemElemental elemental(byte element, int value) {
        return ItemElemental.builder().element(element).value(value).build();
    }

    private static StatSet stats(int itemTemplateId) {
        return new StatSet(Map.of("item_id", itemTemplateId, "name", "Item " + itemTemplateId));
    }
}
