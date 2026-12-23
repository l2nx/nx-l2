/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.itemcontainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class InventoryTest {
    private static final int SWORD_ID = 20_000_020;
    private static final int ARROW_ID = 20_000_021;
    private static final int SHIELD_ID = 20_000_022;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem sword = new EtcItem(new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword")));
    private final EtcItem arrow = new EtcItem(new StatSet(Map.of("item_id", ARROW_ID, "name", "Arrow")));
    private final EtcItem shield =
            new EtcItem(new StatSet(Map.of("item_id", SHIELD_ID, "name", "Shield", "bodypart", "lhand")));

    @BeforeEach
    void managers() {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<Inventory> call) {
            final Doll doll = new Doll();

            assertThatThrownBy(() -> call.accept(doll))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<Inventory>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getPaperdollItem", doll -> doll.getPaperdollItem(Inventory.PAPERDOLL_RHAND)),
                    Named.of("setPaperdollItem", doll -> doll.setPaperdollItem(Inventory.PAPERDOLL_RHAND, null)),
                    Named.of("getPaperdollItems", Inventory::getPaperdollItems),
                    Named.of("getTotalWeight", Inventory::getTotalWeight),
                    Named.of("getWearedMask", Inventory::getWearedMask),
                    Named.of("dropItem", doll -> doll.dropItem(ItemProcessType.NONE, 1, 1, null, null)),
                    Named.of("settle", Inventory::settle));
        }
    }

    /** The client names what is worn by the mask of a part of the body. */
    @Nested
    class PartsOfTheBody {
        @ParameterizedTest(name = "mask {0}")
        @CsvSource({
            "0x80, 5, true", // The right hand.
            "0x4000, 5, true", // Both hands.
            "0x8000, 6, true", // Full armour.
            "0x80000, 2, true", // All of the hair.
            "0, 0, false",
            "5, 5, false"
        })
        void getPaperdollItemByBodyPart_shouldFindWhatIsWornThere(String mask, int slot, boolean found) {
            final Doll doll = new Doll();
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                doll.setPaperdollItem(slot, item(sword));
                return doll.getPaperdollItemByBodyPart(BodyPart.fromMask(Integer.decode(mask))) != null;
            });

            assertThat(actual).isEqualTo(found);
        }
    }

    /** The arrows go with the bow, and what both give is reckoned once. */
    @Nested
    class ItemsThatGoTogether {
        @Test
        void unEquipItemInSlotAndRecord_shouldNameAllThatCameOff_andReckonOnce() {
            final Doll doll = new Doll();
            final Item[] expected = new Item[2];
            final int[] before = new int[1];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                expected[0] = item(sword);
                expected[1] = item(arrow);
                doll.setPaperdollItem(Inventory.PAPERDOLL_RHAND, expected[0]);
                doll.setPaperdollItem(Inventory.PAPERDOLL_LHAND, expected[1]);
                before[0] = doll.reckoned;
                return doll.unEquipItemInSlotAndRecord(Inventory.PAPERDOLL_RHAND);
            });

            assertThat(actual).containsExactly(expected);
            assertThat(doll.reckoned - before[0]).isEqualTo(1);
            final List<Item> stillWorn = WorldLoopExtension.callInPass(() -> doll.getPaperdollItems());
            assertThat(stillWorn).isEmpty();
        }

        @Test
        void unEquipItemInSlotAndRecord_shouldReturnAReadOnlyList() {
            final Doll doll = new Doll();
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                doll.setPaperdollItem(Inventory.PAPERDOLL_RHAND, item(sword));
                return doll.unEquipItemInSlotAndRecord(Inventory.PAPERDOLL_RHAND);
            });

            assertThatThrownBy(actual::clear).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class Paperdoll {
        @Test
        void getPaperdollItems_shouldReturnTheAcceptedItems_whenFiltersAreGiven() {
            final Doll doll = new Doll();
            final Item[] expected = new Item[1];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                expected[0] = item(arrow);
                doll.setPaperdollItem(Inventory.PAPERDOLL_RHAND, item(sword));
                doll.setPaperdollItem(Inventory.PAPERDOLL_LHAND, expected[0]);
                return doll.getPaperdollItems(item -> item.getId() == ARROW_ID);
            });

            assertThat(actual).containsExactly(expected[0]);
        }

        @Test
        void getPaperdollItems_shouldReturnAReadOnlyList() {
            final Doll doll = new Doll();
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                doll.setPaperdollItem(Inventory.PAPERDOLL_RHAND, item(sword));
                return doll.getPaperdollItems();
            });

            assertThatThrownBy(actual::clear).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class Drop {
        @Test
        void dropItem_shouldRemoveTheItem_whenTheInventoryHoldsIt() {
            final Doll doll = new Doll();
            final Item[] dropped = new Item[1];
            final int actual = WorldLoopExtension.callInPass(() -> {
                final Item item = item(sword);
                doll.put(item);
                dropped[0] = doll.dropItem(ItemProcessType.NONE, item.getObjectId(), 1, null, null);
                return doll.getSize();
            });

            assertThat(dropped[0]).isNotNull();
            assertThat(actual).isZero();
        }

        @Test
        void dropItem_shouldKeepTheItem_whenItIsPending() {
            final Doll doll = new Doll();
            final Item[] dropped = new Item[1];
            final int actual = WorldLoopExtension.callInPass(() -> {
                final Item item = item(sword);
                doll.put(item);
                ItemContainerTest.whilePending(item, () -> {
                    dropped[0] = doll.dropItem(ItemProcessType.NONE, item.getObjectId(), 1, null, null);
                    return null;
                });
                return doll.getSize();
            });

            assertThat(dropped).containsOnlyNulls();
            assertThat(actual).isOne();
        }

        @Test
        void dropItem_shouldReturnNull_whenTheInventoryDoesNotHoldTheItem() {
            final Doll doll = new Doll();
            final Item actual = WorldLoopExtension.callInPass(
                    () -> doll.dropItem(ItemProcessType.NONE, item(sword).getObjectId(), 1, null, null));

            assertThat(actual).isNull();
        }
    }

    @Nested
    class Equip {
        @Test
        void equipItem_shouldEquipTheItem_whenItIsNotPending() {
            final Doll doll = new Doll();
            final Item[] expected = new Item[1];
            final Item actual = WorldLoopExtension.callInPass(() -> {
                expected[0] = item(shield);
                doll.put(expected[0]);
                doll.equipItem(expected[0]);
                return doll.getPaperdollItem(Inventory.PAPERDOLL_LHAND);
            });

            assertThat(actual).isSameAs(expected[0]);
        }

        @Test
        void equipItem_shouldLeaveThePaperdoll_whenTheItemIsPending() {
            final Doll doll = new Doll();
            final Item actual = WorldLoopExtension.callInPass(() -> {
                final Item item = item(shield);
                doll.put(item);
                ItemContainerTest.whilePending(item, () -> {
                    doll.equipItem(item);
                    return null;
                });
                return doll.getPaperdollItem(Inventory.PAPERDOLL_LHAND);
            });

            assertThat(actual).isNull();
        }
    }

    private Item item(EtcItem template) {
        return new Item(registry.allocateTransient(), template);
    }

    private static final class Doll extends Inventory {
        private final Creature owner = mock(Creature.class);
        private int reckoned;

        @Override
        void give(EquipmentBonus bonus) {
            reckoned++;
            super.give(bonus);
        }

        @Override
        void moveWhatGoesWith(int slot, Item takenOff, Item putOn) {
            if ((slot == PAPERDOLL_RHAND) && (takenOff != null)) {
                setPaperdollItem(PAPERDOLL_LHAND, null);
            }
        }

        void put(Item item) {
            addItem(item);
        }

        @Override
        protected Creature getOwner() {
            return owner;
        }

        @Override
        protected ItemLocation getBaseLocation() {
            return ItemLocation.INVENTORY;
        }

        @Override
        protected ItemLocation getEquipLocation() {
            return ItemLocation.PAPERDOLL;
        }
    }
}
