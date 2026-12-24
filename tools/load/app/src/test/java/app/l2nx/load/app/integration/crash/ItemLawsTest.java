/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.Barter;
import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.PaidLines;
import app.l2nx.load.app.integration.crash.model.Recipe;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.RowChange.Kind;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ItemLawsTest {
    private static final int SWORD = 2;
    private static final int ARROW = 17;
    private static final int ADENA = 57;
    private static final int CAP = 41;
    private static final int RING = 116;
    private static final int SCROLL = 956;
    private static final int UNSEEDED = 1835;
    private static final int ORE = 1869;
    private static final int COLLAR = 2375;
    private static final int FOOD = 2515;
    private static final int BOLT = 9632;
    private static final int TOOTH = 9_809;
    private static final int FRAGMENT = 10_633;

    private final ItemLaws laws = new ItemLaws(
            Set.of(ARROW, ADENA, ORE, BOLT, FRAGMENT, SCROLL),
            FOOD,
            ADENA,
            Map.of(ARROW, 7L),
            List.of(
                    Recipe.builder()
                            .id(1)
                            .counter(ORE)
                            .changes(Map.of(ARROW, -4L, ORE, -2L, BOLT, 500L))
                            .price(101)
                            .build(),
                    Recipe.builder()
                            .id(2)
                            .counter(FRAGMENT)
                            .changes(Map.of(FRAGMENT, -1L, ADENA, -900L, SCROLL, 1L))
                            .build()),
            Barter.builder()
                    .templateId(TOOTH)
                    .pieces(25)
                    .products(Set.of(CAP, RING))
                    .build());
    private int commits;

    @BeforeEach
    void seed() {
        commit(
                StreamMark.SEEDED,
                item(Kind.INSERT, "sword", "INVENTORY", SWORD, 1, 3),
                child("item_augmentations", Kind.INSERT, "sword", "augmentation_id", "77"),
                child("item_elementals", Kind.INSERT, "sword", "element", "0", "element_value", "150"),
                item(Kind.INSERT, "arrows of A", "INVENTORY", ARROW, 100, 0),
                item(Kind.INSERT, "arrows of B", "INVENTORY", ARROW, 50, 0),
                item(Kind.INSERT, "adena", "INVENTORY", ADENA, 10_000, 0),
                item(Kind.INSERT, "ore", "INVENTORY", ORE, 100, 0),
                item(Kind.INSERT, "bolts", "INVENTORY", BOLT, 10, 0),
                item(Kind.INSERT, "fragments", "INVENTORY", FRAGMENT, 10, 0),
                item(Kind.INSERT, "food", "INVENTORY", FOOD, 1_000, 0),
                item(Kind.INSERT, "teeth", "INVENTORY", TOOTH, 100, 0));
    }

    @Nested
    class Move {
        @Test
        void violation_shouldBeEmpty_whenBothSidesCommitTogether() {
            commit(arrows("arrows of A", 70), arrows("arrows of B", 80));
            commit(arrows("arrows of A", 150), delete("items", "arrows of B"));
            commit(mail(Kind.INSERT, "ATTACHED"), inMail("sword"));

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldNameTheCommit_whenTheGiverCommitsBeforeTheReceiver() {
            commit(arrows("arrows of A", 70));
            commit(arrows("arrows of B", 80));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual)
                            .startsWith("Commit 2 (transaction 1002): template 17 was 150, is 120")
                            .contains("arrows of A"));
        }

        @Test
        void violation_shouldBeFound_whenTheReceiverCommitsBeforeTheGiver() {
            commit(arrows("arrows of B", 80));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("template 17 was 150, is 180"));
        }

        @Test
        void violation_shouldKeepTheFirst_whenMoreFollow() {
            commit(arrows("arrows of A", 70));
            commit(delete("items", "sword"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).startsWith("Commit 2 "));
        }
    }

    @Nested
    class Fee {
        @Test
        void violation_shouldBeEmpty_whenAWarehouseTakesItsFeeForEachLine() {
            commit(
                    item(Kind.UPDATE, "sword", "WAREHOUSE", SWORD, 1, 3),
                    item(Kind.UPDATE, "arrows of A", "CLANWH", ARROW, 100, 0),
                    adena(9_940));
            commit(adena(9_910));

            assertThat(laws.violation()).isEmpty();
            assertThat(laws.paidLines())
                    .extracting(PaidLines::feesWithoutAGrowth)
                    .containsExactly(0, 1);
        }

        @ParameterizedTest
        @ValueSource(ints = {10_000, 9_975, 10_030})
        void violation_shouldBeFound_whenAWarehouseTakesAnotherFee(int left) {
            commit(item(Kind.UPDATE, "sword", "WAREHOUSE", SWORD, 1, 3), adena(left));

            assertThat(laws.violation()).isPresent();
        }

        @Test
        void violation_shouldBeEmpty_whenAFreightTakesItsFee() {
            commit(freight(9_000));

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldBeFound_whenAFreightCommitsWithoutItsFee() {
            commit(freight(10_000));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("FREIGHT_SEND took 0 adena, not 1000"));
        }

        @ParameterizedTest(name = "{0} adena left: {1}")
        @CsvSource({"8900, true", "10000, false", "9900, false", "7900, false"})
        void violation_shouldBeEmpty_onlyWhenAMailTakesItsFee(long adenaLeft, boolean lawful) {
            commit(
                    mail(Kind.INSERT, "ATTACHED"),
                    inMail("sword"),
                    adena(adenaLeft),
                    change("value_transactions", Kind.INSERT, "type", "MAIL_SEND"),
                    change("value_ledger", Kind.INSERT, "holder_type", "INVENTORY"),
                    change("value_ledger", Kind.INSERT, "holder_type", "MAIL"));

            assertThat(laws.violation().isEmpty()).isEqualTo(lawful);
        }

        @ParameterizedTest(name = "paid to the sender: {0}")
        @ValueSource(booleans = {true, false})
        void violation_shouldBeEmpty_onlyWhenAMailIsPaidOnDelivery(boolean paid) {
            commit(
                    change(
                            "mails",
                            Kind.INSERT,
                            "id",
                            "mail",
                            "attachments",
                            "RECEIVED",
                            "cod_adena",
                            "700",
                            "receiver_id",
                            "A",
                            "sender_id",
                            "B"),
                    item(Kind.UPDATE, "sword", "INVENTORY", SWORD, 1, 3),
                    change("value_transactions", Kind.INSERT, "type", "MAIL_RECEIVE"),
                    payment("A", -700),
                    payment(paid ? "B" : "C", 700));

            assertThat(laws.violation().isEmpty()).isEqualTo(paid);
        }

        private static RowChange payment(String characterId, long delta) {
            return change(
                    "value_ledger",
                    Kind.INSERT,
                    "holder_type",
                    "INVENTORY",
                    "holder_id",
                    characterId,
                    "item_template_id",
                    String.valueOf(ADENA),
                    "delta",
                    String.valueOf(delta));
        }

        @Test
        void violation_shouldBeFound_whenAnItemComesOutOfAMailForAFee() {
            commit(
                    item(Kind.UPDATE, "sword", "INVENTORY", SWORD, 1, 3),
                    adena(9_900),
                    change("value_transactions", Kind.INSERT, "type", "MAIL_RECEIVE"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("MAIL_RECEIVE took 100 adena, not 0"));
        }

        private RowChange[] freight(long adenaLeft) {
            return new RowChange[] {
                item(Kind.UPDATE, "arrows of A", "FREIGHT", ARROW, 100, 0),
                adena(adenaLeft),
                change("value_transactions", Kind.INSERT, "type", "FREIGHT_SEND"),
                change("value_ledger", Kind.INSERT, "holder_type", "INVENTORY"),
                change("value_ledger", Kind.INSERT, "holder_type", "FREIGHT")
            };
        }

        private RowChange adena(long count) {
            return item(Kind.UPDATE, "adena", "INVENTORY", ADENA, count, 0);
        }
    }

    @Nested
    class PetFood {
        @Test
        void violation_shouldBeEmpty_whenAPetEatsOfWhatItWasGiven() {
            commit(food("food", 600), item(Kind.INSERT, "given", "PET", FOOD, 400, 0));
            commit(food("given", 400 - ItemLaws.MOST_EATEN_IN_A_COMMIT));
            commit(food("given", 379));

            assertThat(laws.violation()).isEmpty();
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(longs = {900, 1_001})
        void violation_shouldBeFound_whenAPartIsLostOrDoubled(long count) {
            commit(food("food", count));

            assertThat(laws.violation())
                    .hasValueSatisfying(
                            actual -> assertThat(actual).contains("the food of the pets was 1000, is " + count));
        }

        private RowChange food(String id, long count) {
            return item(Kind.UPDATE, id, id.equals("food") ? "INVENTORY" : "PET", FOOD, count, 0);
        }
    }

    @Nested
    class WholeItem {
        @Test
        void violation_shouldBeFound_whenLost() {
            commit(delete("items", "sword"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("lost StoredItem[templateId=2"));
        }

        @Test
        void violation_shouldBeFound_whenDoubled() {
            commit(
                    item(Kind.INSERT, "copy", "INVENTORY", SWORD, 1, 3),
                    child("item_augmentations", Kind.INSERT, "copy", "augmentation_id", "77"),
                    child("item_elementals", Kind.INSERT, "copy", "element", "0", "element_value", "150"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual)
                            .contains("an extra row of StoredItem[templateId=2")
                            .doesNotContain("lost"));
        }

        @Test
        void violation_shouldBeFound_whenItsEnchantLevelChanges() {
            commit(item(Kind.UPDATE, "sword", "INVENTORY", SWORD, 1, 0));

            assertThat(laws.violation())
                    .hasValueSatisfying(
                            actual -> assertThat(actual).contains("lost StoredItem", "an extra row of StoredItem"));
        }

        @Test
        void violation_shouldBeFound_whenItLosesItsAugmentation() {
            commit(child("item_augmentations", Kind.DELETE, "sword"));

            assertThat(laws.violation()).isPresent();
        }

        @Test
        void violation_shouldBeFound_whenAnAttributeChanges() {
            commit(child("item_elementals", Kind.UPDATE, "sword", "element", "0", "element_value", "145"));

            assertThat(laws.violation()).isPresent();
        }

        @Test
        void violation_shouldBeEmpty_whenItsChildRowsAreWrittenAgain() {
            commit(
                    child("item_augmentations", Kind.DELETE, "sword"),
                    child("item_elementals", Kind.DELETE, "sword", "element", "0"),
                    child("item_augmentations", Kind.INSERT, "sword", "augmentation_id", "77"),
                    child("item_elementals", Kind.INSERT, "sword", "element", "0", "element_value", "150"));

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldBeEmpty_whenTheGameHandsOutATemplateThatWasNotSeeded() {
            commit(item(Kind.INSERT, "soulshots", "INVENTORY", UNSEEDED, 100, 0));

            assertThat(laws.violation()).isEmpty();
        }
    }

    @Nested
    class Ground {
        @BeforeEach
        void drop() {
            commit(item(Kind.UPDATE, "sword", "VOID", SWORD, 1, 3));
        }

        @Test
        void violation_shouldBeEmpty_whenTheStartRemovesADroppedItemWithoutAPlace() {
            commit(StreamMark.STARTING);
            commit(delete("items", "sword"));
            commit(StreamMark.STARTED);
            commit(arrows("arrows of A", 100));

            assertThat(laws.violation()).isEmpty();
            assertThat(laws.removedByStarts()).isEqualTo(1);
        }

        @Test
        void violation_shouldBeFound_whenARunningServerRemovesADroppedItem() {
            commit(delete("items", "sword"));

            assertThat(laws.violation()).isPresent();
        }

        @Test
        void violation_shouldBeFound_whenTheStartRemovesADroppedItemWithAPlace() {
            commit(place(Kind.INSERT, "sword"));
            commit(StreamMark.STARTING);
            // The database deletes the child rows along.
            commit(
                    delete("items", "sword"),
                    place(Kind.DELETE, "sword"),
                    child("item_augmentations", Kind.DELETE, "sword"),
                    child("item_elementals", Kind.DELETE, "sword", "element", "0"));

            assertThat(laws.violation()).isPresent();
        }

        @Test
        void violation_shouldBeFound_whenAnItemRemovedByTheStartComesBack() {
            commit(StreamMark.STARTING);
            commit(delete("items", "sword"));
            commit(StreamMark.STARTED);
            commit(item(Kind.INSERT, "sword", "INVENTORY", SWORD, 1, 3));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("an extra row of StoredItem"));
        }

        @Test
        void violation_shouldBeFound_whenAHeldItemKeepsItsPlace() {
            commit(place(Kind.INSERT, "sword"));
            commit(item(Kind.UPDATE, "sword", "INVENTORY", SWORD, 1, 3));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("on the ground and in INVENTORY"));
        }

        @Test
        void violation_shouldBeEmpty_whenADropOnASavedGroundCommitsWithItsPlace() {
            startWithSavedGround();
            commit(item(Kind.UPDATE, "arrows of B", "VOID", ARROW, 50, 0), place(Kind.INSERT, "arrows of B"));
            commit(StreamMark.STARTING);
            commit(StreamMark.STARTED);

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldBeFound_whenADropOnASavedGroundCommitsBeforeItsPlace() {
            startWithSavedGround();
            commit(item(Kind.UPDATE, "arrows of B", "VOID", ARROW, 50, 0));
            commit(place(Kind.INSERT, "arrows of B"));

            assertThat(laws.violation())
                    .hasValueSatisfying(
                            actual -> assertThat(actual).contains("dropped on a saved ground without a place"));
        }

        private void startWithSavedGround() {
            commit(StreamMark.STARTING);
            commit(StreamMark.GROUND_SAVED);
            commit(delete("items", "sword"));
            commit(StreamMark.STARTED);
        }
    }

    @Nested
    class Payments {
        @BeforeEach
        void hand() {
            commit(change("character_recipes", Kind.INSERT, "character_id", "A", "recipe_id", "1"));
            commit(owned("arrows of A", ARROW, 100, "A"), owned("arrows of B", ARROW, 50, "B"));
            commit(owned("adena", ADENA, 10_000, "B"));
            commit(StreamMark.STARTING);
            commit(StreamMark.GOODS_ONLY_SOLD);
            commit(StreamMark.STARTED);
        }

        @Test
        void violation_shouldBeEmpty_whenTenArrowsArePaidInTheirCommit() {
            commit(
                    owned("arrows of A", ARROW, 90, "A"),
                    owned("arrows of B", ARROW, 60, "B"),
                    owned("adena", ADENA, 9_930, "B"),
                    owned("adena of A", ADENA, 70, "A"));

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldBeFound_whenTheGoodsCommitWithoutTheirPrice() {
            commit(owned("arrows of A", ARROW, 90, "A"), owned("arrows of B", ARROW, 60, "B"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual)
                            .contains("goods and adena of A are worth -70", "goods and adena of B are worth +70"));
        }

        /** B orders from A: four arrows of 7 and two of the ore for 500 bolts and 101 adena. */
        @Test
        void violation_shouldBeEmpty_whenMaterialsProductAndPriceCommitTogether() {
            commit(owned("ore", ORE, 100, "B"), owned("bolts", BOLT, 10, "B"));
            commit(
                    owned("arrows of B", ARROW, 42, "B"),
                    owned("ore", ORE, 96, "B"),
                    owned("bolts", BOLT, 1_010, "B"),
                    owned("adena", ADENA, 9_798, "B"),
                    owned("adena of A", ADENA, 202, "A"));

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldBeFound_whenTheProductIsMissing() {
            commit(owned("ore", ORE, 100, "B"), owned("bolts", BOLT, 10, "B"));
            commit(
                    owned("arrows of B", ARROW, 46, "B"),
                    owned("ore", ORE, 98, "B"),
                    owned("adena", ADENA, 9_899, "B"),
                    owned("adena of A", ADENA, 101, "A"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("template 9632 was 510, is 10"));
        }

        @Test
        void violation_shouldBeFound_whenTheCrafterIsNotPaid() {
            commit(owned("ore", ORE, 100, "B"), owned("bolts", BOLT, 10, "B"));
            commit(owned("arrows of B", ARROW, 46, "B"), owned("ore", ORE, 98, "B"), owned("bolts", BOLT, 510, "B"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual)
                            .contains("goods and adena of B are worth +101", "the crafter did not get its 101 adena"));
        }

        @Test
        void violation_shouldBeFound_whenSomebodyElseGetsThePriceOfTheCrafter() {
            commit(owned("ore", ORE, 100, "B"), owned("bolts", BOLT, 10, "B"));
            commit(
                    owned("arrows of B", ARROW, 46, "B"),
                    owned("ore", ORE, 98, "B"),
                    owned("bolts", BOLT, 510, "B"),
                    owned("adena", ADENA, 9_899, "B"),
                    owned("adena of C", ADENA, 101, "C"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual)
                            .contains("goods and adena of C are worth +101", "the crafter did not get its 101 adena"));
        }

        @Test
        void violation_shouldBeEmpty_whenTheCrafterCraftsForItself() {
            commit(owned("ore", ORE, 100, "A"), owned("bolts", BOLT, 10, "A"));
            commit(owned("arrows of A", ARROW, 96, "A"), owned("ore", ORE, 98, "A"), owned("bolts", BOLT, 510, "A"));

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldBeEmpty_whenAnExchangeCommitsAsAWhole() {
            exchange(8_200, 2);

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldBeFound_whenAnExchangeGivesNothing() {
            exchange(8_200, 0);

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("template 956 was 2, is 0"));
        }

        @Test
        void violation_shouldBeFound_whenAnExchangeTakesNothing() {
            commit(owned("scrolls", SCROLL, 1, "B"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("template 956 was 0, is 1"));
        }

        @Test
        void violation_shouldBeFound_whenAnExchangeCostsNoAdena() {
            exchange(10_000, 2);

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("goods and adena of B are worth +1800"));
        }

        @Test
        void violation_shouldBeFound_whenOnlyThePriceOfAnExchangeCommits() {
            commit(owned("adena", ADENA, 8_200, "B"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("0 warehouse lines took 1800 adena"));
        }

        /** Two pieces of B for two scrolls and 1,800 adena. */
        private void exchange(long adenaLeft, long scrolls) {
            commit(owned("fragments", FRAGMENT, 10, "B"));
            commit(
                    owned("fragments", FRAGMENT, 8, "B"),
                    owned("adena", ADENA, adenaLeft, "B"),
                    owned("scrolls", SCROLL, scrolls, "B"));
        }

        private static RowChange owned(String id, int template, long count, String owner) {
            final RowChange item = item(Kind.UPDATE, id, "INVENTORY", template, count, 0);
            final Map<String, String> columns = new HashMap<>(item.columns());
            columns.put("owner_id", owner);
            return item.toBuilder().columns(columns).build();
        }
    }

    @Nested
    class Barters {
        @Test
        void violation_shouldBeEmpty_whenAnyOfTheItemsIsGivenForThePieces() {
            commit(teeth(75), item(Kind.INSERT, "cap", "INVENTORY", CAP, 1, 0));
            commit(teeth(50), item(Kind.INSERT, "ring", "INVENTORY", RING, 1, 0));

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldBeFound_whenNothingIsGivenForThePieces() {
            commit(teeth(75));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("were worth 100 pieces, are worth 75"));
        }

        @Test
        void violation_shouldBeFound_whenTheItemIsLostLater() {
            commit(teeth(75), item(Kind.INSERT, "cap", "INVENTORY", CAP, 1, 0));
            commit(delete("items", "cap"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("were worth 100 pieces, are worth 75"));
        }

        private static RowChange teeth(long count) {
            return item(Kind.UPDATE, "teeth", "INVENTORY", TOOTH, count, 0);
        }
    }

    @Nested
    class RefusedValue {
        @Test
        void violation_shouldBeEmpty_whenTheDatabaseTakesTheLevelItRefused() {
            commit(StreamMark.REFUSED_VALUE_TAKEN);
            commit(item(Kind.UPDATE, "sword", "INVENTORY", SWORD, 1, SeededItems.REFUSED_ENCHANT_LEVEL));

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldBeFound_whenTheLevelIsLostAgain() {
            commit(StreamMark.REFUSED_VALUE_TAKEN);
            commit(item(Kind.UPDATE, "sword", "INVENTORY", SWORD, 1, SeededItems.REFUSED_ENCHANT_LEVEL));
            commit(item(Kind.UPDATE, "sword", "INVENTORY", SWORD, 1, 3));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("lost StoredItem[templateId=2,"));
        }

        @Test
        void violation_shouldBeFound_whenTheLevelIsStoredBefore() {
            commit(item(Kind.UPDATE, "sword", "INVENTORY", SWORD, 1, SeededItems.REFUSED_ENCHANT_LEVEL));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("lost StoredItem[templateId=2,"));
        }
    }

    @Nested
    class Collars {
        @BeforeEach
        void seedAgain() {
            commit(
                    StreamMark.SEEDED,
                    item(Kind.INSERT, "collar", "INVENTORY", COLLAR, 1, 1),
                    child("pets", Kind.INSERT, "collar", "pet_level", "1"),
                    item(Kind.INSERT, "other collar", "INVENTORY", COLLAR, 1, 1),
                    child("pets", Kind.INSERT, "other collar", "pet_level", "1"));
        }

        @Test
        void violation_shouldBeEmpty_whenTheCollarOfADeadPetGoes() {
            commit(StreamMark.COLLAR_GOES);
            commit(delete("items", "collar"), child("pets", Kind.DELETE, "collar"));
            commit(StreamMark.STARTING);

            assertThat(laws.violation()).isEmpty();
        }

        @Test
        void violation_shouldBeFound_whenTheCollarIsStillThereAtTheNextStart() {
            commit(StreamMark.COLLAR_GOES);
            commit(StreamMark.STARTING);

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("the collar of a pet that is gone"));
        }

        @Test
        void violation_shouldBeFound_whenASecondCollarGoes() {
            commit(StreamMark.COLLAR_GOES);
            commit(delete("items", "collar"));
            commit(delete("items", "other collar"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("lost StoredItem[templateId=2375"));
        }

        @Test
        void violation_shouldBeFound_whenAnotherItemGoesInstead() {
            commit(StreamMark.COLLAR_GOES);
            commit(delete("items", "sword"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("lost StoredItem[templateId=2,"));
        }
    }

    @Nested
    class Mails {
        @Test
        void violation_shouldBeFound_whenASettledMailKeepsItsItem() {
            commit(mail(Kind.INSERT, "RECEIVED"), inMail("sword"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("mails with items"));
        }

        @Test
        void violation_shouldBeFound_whenAMailLosesItsItemUnsettled() {
            commit(mail(Kind.INSERT, "ATTACHED"));

            assertThat(laws.violation())
                    .hasValueSatisfying(actual -> assertThat(actual).contains("mails with items"));
        }
    }

    private static RowChange mail(Kind kind, String attachments) {
        return change("mails", kind, "id", "mail", "attachments", attachments);
    }

    private static RowChange inMail(String id) {
        final RowChange item = item(Kind.UPDATE, id, "MAIL", SWORD, 1, 3);
        final Map<String, String> columns = new HashMap<>(item.columns());
        columns.put("mail_id", "mail");
        return item.toBuilder().columns(columns).build();
    }

    private void commit(RowChange... changes) {
        accept(List.of(), changes);
    }

    private void commit(StreamMark mark, RowChange... changes) {
        accept(List.of(mark), changes);
    }

    private void accept(List<StreamMark> marks, RowChange... changes) {
        commits++;
        laws.accept(Commit.builder()
                .number(commits)
                .transactionId(1_000 + commits)
                .at(Instant.ofEpochSecond(commits))
                .changes(Arrays.asList(changes))
                .marks(marks)
                .build());
    }

    private static RowChange arrows(String id, long count) {
        return item(Kind.UPDATE, id, "INVENTORY", ARROW, count, 0);
    }

    private static RowChange item(Kind kind, String id, String location, int template, long count, int enchant) {
        return change(
                "items",
                kind,
                "id",
                id,
                "location",
                location,
                "item_template_id",
                String.valueOf(template),
                "count",
                String.valueOf(count),
                "enchant_level",
                String.valueOf(enchant));
    }

    private static RowChange place(Kind kind, String itemId) {
        return change("ground_items", kind, "item_id", itemId);
    }

    private static RowChange delete(String table, String id) {
        return change(table, Kind.DELETE, "id", id);
    }

    private static RowChange child(String table, Kind kind, String itemId, String... columns) {
        final RowChange change = change(table, kind, columns);
        final Map<String, String> withItem = new HashMap<>(change.columns());
        withItem.put("item_id", itemId);
        return change.toBuilder().columns(withItem).build();
    }

    private static RowChange change(String table, Kind kind, String... columns) {
        final Map<String, String> values = new HashMap<>();
        for (int index = 0; index < columns.length; index += 2) {
            values.put(columns[index], columns[index + 1]);
        }
        return RowChange.builder()
                .table("game." + table)
                .kind(kind)
                .columns(values)
                .build();
    }
}
