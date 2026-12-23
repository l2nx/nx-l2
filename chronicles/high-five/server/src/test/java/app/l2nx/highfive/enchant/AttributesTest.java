/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.ElementalItemHolder;
import app.l2nx.highfive.data.xml.ElementalAttributeData;
import app.l2nx.highfive.enchant.view.AttributeEnchanted;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ElementalItemType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

/** Putting an attribute on an item and taking it off, with real items. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class AttributesTest {
    private static final int SWORD = 57_101;
    private static final int MAIL = 57_102;
    private static final int FIRE_STONE = 57_110;
    private static final int WATER_STONE = 57_111;
    /** The most a stone gives: the third level. */
    private static final int WEAPON_LIMIT = 150;

    private double chance;
    private HeldItems items;
    private MockedStatic<ElementalAttributeData> data;
    private Player player;

    @BeforeEach
    void standWithStones() {
        chance = PlayerConfig.ENCHANT_CHANCE_ELEMENT_STONE;
        PlayerConfig.ENCHANT_CHANCE_ELEMENT_STONE = 100;
        items = new HeldItems();
        final ElementalAttributeData stones = mock(ElementalAttributeData.class);
        when(stones.getElementalItem(FIRE_STONE))
                .thenReturn(new ElementalItemHolder(FIRE_STONE, Elementals.FIRE, ElementalItemType.STONE));
        when(stones.getElementalItem(WATER_STONE))
                .thenReturn(new ElementalItemHolder(WATER_STONE, Elementals.WATER, ElementalItemType.STONE));
        data = mockStatic(ElementalAttributeData.class);
        data.when(ElementalAttributeData::getInstance).thenReturn(stones);
        WorldLoopExtension.runInPass(() -> {
            player = items.player(80, 100, 1_000_000);
        });
    }

    @AfterEach
    void release() {
        data.close();
        items.close();
        PlayerConfig.ENCHANT_CHANCE_ELEMENT_STONE = chance;
    }

    private Item weapon(String grade) {
        return hold(items.weapon(SWORD, "crystal_type", grade, "element_enabled", true), 1);
    }

    private Item armor() {
        final Map<String, Object> stats = new HashMap<>(Map.of(
                "item_id", MAIL, "name", "Mail", "bodypart", "chest", "crystal_type", "S", "element_enabled", true));
        return hold(items.known(new Armor(new StatSet(stats))), 1);
    }

    private Item stones(int id, int count) {
        return hold(items.template(id, "is_stackable", true), count);
    }

    private Item hold(ItemTemplate template, long count) {
        return WorldLoopExtension.callInPass(() -> items.hold(player.getInventory(), template, count));
    }

    private void add(Item stone, Item item) {
        add(stone, item, 1);
    }

    private void add(Item stone, Item item, long attempts) {
        WorldLoopExtension.runInPass(() -> {
            EnchantWindows.openWithStone(player, stone);
            Attributes.enchant(player, item.getObjectId(), attempts);
        });
    }

    private void takeOff(Item item, byte element) {
        WorldLoopExtension.runInPass(() -> Attributes.remove(player, item.getObjectId(), element));
    }

    private AttributeEnchanted told() {
        final ArgumentCaptor<ViewEvent> events = ArgumentCaptor.forClass(ViewEvent.class);
        verify(player, atLeast(1)).tell(events.capture());
        return events.getAllValues().stream()
                .filter(AttributeEnchanted.class::isInstance)
                .map(AttributeEnchanted.class::cast)
                .reduce((_, last) -> last)
                .orElseThrow();
    }

    private static List<String> attributes(Item item) {
        return WorldLoopExtension.callInPass(() -> item.getElementals() == null
                ? List.of()
                : Arrays.stream(item.getElementals()).map(Elementals::toString).toList());
    }

    private long held(int itemId) {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    @Test
    void add_shouldGiveAWeaponMoreAtFirst_andOneStoneEachTime() {
        final Item sword = weapon("S");
        final Item stones = stones(FIRE_STONE, 5);

        add(stones, sword);
        assertThat(attributes(sword)).containsExactly("Fire +20");
        add(stones, sword);

        assertThat(attributes(sword)).containsExactly("Fire +25");
        assertThat(held(FIRE_STONE)).isEqualTo(3);
    }

    @Test
    void add_shouldProtectAnArmor_againstTheOppositeElement() {
        final Item mail = armor();

        add(stones(FIRE_STONE, 5), mail);

        assertThat(attributes(mail)).containsExactly("Water +6");
        assertThat(held(FIRE_STONE)).isEqualTo(4);
    }

    @Test
    void add_shouldTakeTheStone_whenItFails() {
        PlayerConfig.ENCHANT_CHANCE_ELEMENT_STONE = 0;
        final Item sword = weapon("S");

        add(stones(FIRE_STONE, 5), sword);

        assertThat(attributes(sword)).isEmpty();
        assertThat(held(FIRE_STONE)).isEqualTo(4);
    }

    @Test
    void add_shouldTakeNoStone_whenTheItemHasTheMostTheStoneCanGive() {
        final Item sword = weapon("S");
        WorldLoopExtension.runInPass(() -> sword.setElementAttr(Elementals.FIRE, WEAPON_LIMIT));

        add(stones(FIRE_STONE, 5), sword);

        assertThat(attributes(sword)).containsExactly("Fire +150");
        assertThat(held(FIRE_STONE)).isEqualTo(5);
    }

    @Test
    void add_shouldNotGoOverTheMostTheStoneCanGive() {
        final Item sword = weapon("S");
        WorldLoopExtension.runInPass(() -> sword.setElementAttr(Elementals.FIRE, WEAPON_LIMIT - 2));

        add(stones(FIRE_STONE, 5), sword);

        assertThat(attributes(sword)).containsExactly("Fire +150");
    }

    @ParameterizedTest(name = "a weapon: {0}")
    @ValueSource(booleans = {true, false})
    void enchant_shouldRefuseAnAttributeTheItemCannotHaveNextToItsOwn(boolean weapon) {
        final Item item = weapon ? weapon("S") : armor();
        add(stones(FIRE_STONE, 5), item);
        final List<String> own = attributes(item);

        add(stones(WATER_STONE, 5), item);

        assertThat(attributes(item)).isEqualTo(own);
        assertThat(held(WATER_STONE)).isEqualTo(5);
    }

    @Test
    void enchant_shouldEndTheExchangeAndUseNoStone_whileAnExchangeIsOpen() {
        final Item sword = weapon("S");
        final Item stones = stones(FIRE_STONE, 5);

        WorldLoopExtension.runInPass(() -> {
            EnchantWindows.openWithStone(player, stones);
            try (MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class)) {
                exchanges.when(() -> Exchanges.isOpen(player)).thenReturn(true);
                Attributes.enchant(player, sword.getObjectId(), 1);
                exchanges.verify(() -> Exchanges.cancel(player));
            }
            assertThat(EnchantWindows.isAnyOpen(player)).isFalse();
        });

        assertThat(attributes(sword)).isEmpty();
        assertThat(held(FIRE_STONE)).isEqualTo(5);
    }

    @Test
    void enchant_shouldUseStonesUntilTheItemHasTheMost() {
        final Item sword = weapon("S");
        WorldLoopExtension.runInPass(() -> sword.setElementAttr(Elementals.FIRE, WEAPON_LIMIT - 12));

        add(stones(FIRE_STONE, 9), sword, 9);

        assertThat(attributes(sword)).containsExactly("Fire +150");
        assertThat(held(FIRE_STONE)).isEqualTo(6);
        assertThat(told())
                .isEqualTo(AttributeEnchanted.builder()
                        .weapon(true)
                        .attribute(Elementals.FIRE)
                        .powerBefore(138)
                        .power(150)
                        .step(2)
                        .succeeded(3)
                        .build());
    }

    @Test
    void enchant_shouldStopAtTheFirstFailure() {
        PlayerConfig.ENCHANT_CHANCE_ELEMENT_STONE = 0;
        final Item sword = weapon("S");

        add(stones(FIRE_STONE, 9), sword, 9);

        assertThat(held(FIRE_STONE)).isEqualTo(8);
        assertThat(told().failed()).isOne();
    }

    @ParameterizedTest(name = "{0} attempts with 3 stones")
    @CsvSource({"9, 0, 30", "2, 1, 25", "0, 3, 0", "-1, 3, 0"})
    void enchant_shouldUseNoMoreStonesThanThereAre_orThanAsked(long attempts, long left, int power) {
        final Item sword = weapon("S");

        add(stones(FIRE_STONE, 3), sword, attempts);

        assertThat(held(FIRE_STONE)).isEqualTo(left);
        assertThat(attributes(sword)).isEqualTo(power == 0 ? List.of() : List.of("Fire +" + power));
    }

    @ParameterizedTest(name = "a weapon of grade {0} for {1}")
    @CsvSource({"S, 50000", "S80, 100000", "S84, 200000"})
    void takeOff_shouldCostByTheGrade(String grade, int price) {
        final Item sword = weapon(grade);
        WorldLoopExtension.runInPass(() -> sword.setElementAttr(Elementals.FIRE, 25));
        hold(items.adena(), 1_000_000);

        takeOff(sword, Elementals.FIRE);

        assertThat(attributes(sword)).isEmpty();
        assertThat(held(Inventory.ADENA_ID)).isEqualTo(1_000_000 - price);
    }

    @Test
    void takeOff_shouldLeaveTheAttribute_ofAnItemWithoutAPrice() {
        final Item sword = weapon("A");
        WorldLoopExtension.runInPass(() -> sword.setElementAttr(Elementals.FIRE, 25));
        hold(items.adena(), 1_000_000);

        takeOff(sword, Elementals.FIRE);

        assertThat(attributes(sword)).containsExactly("Fire +25");
        assertThat(held(Inventory.ADENA_ID)).isEqualTo(1_000_000);
    }

    @Test
    void takeOff_shouldLeaveTheAttribute_withoutTheMoney() {
        final Item sword = weapon("S");
        WorldLoopExtension.runInPass(() -> sword.setElementAttr(Elementals.FIRE, 25));
        hold(items.adena(), 49_999);

        takeOff(sword, Elementals.FIRE);

        assertThat(attributes(sword)).containsExactly("Fire +25");
        assertThat(held(Inventory.ADENA_ID)).isEqualTo(49_999);
    }
}
