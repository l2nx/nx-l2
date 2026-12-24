/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.prices;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.scripts.prices.Deal.Thing;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ProfitSearchTest {
    private static final Thing SWORD = Thing.of(1);
    private static final Thing CRYSTAL = Thing.of(2);
    private static final Thing BOX = Thing.of(3);

    /** A sword costs what it brings, a crystal and a box more. */
    private final List<Deal> deals = new ArrayList<>(List.of(
            shop("grocer", 100, SWORD),
            shop("jeweller", 50, CRYSTAL),
            shop("grocer", 10, BOX),
            sale(SWORD, 100),
            sale(CRYSTAL, 20),
            sale(BOX, 1)));

    @Test
    void nothingPays_whenEveryWayLosesOrIsEven() {
        assertThat(certain()).isEmpty();
        assertThat(onAverage()).isEmpty();
    }

    @Test
    void aWayOfSeveralSteps_shouldBeToldFromThePriceToTheSale() {
        deals.add(Deal.certain("crystallizer", Map.of(SWORD, 1.0), Map.of(CRYSTAL, 6.0)));

        assertThat(certain()).containsExactly("""
                100 adena become 120, 20 more:
                    grocer: 100 adena for 1 sword
                    crystallizer: 1 sword for 6 crystal
                    merchant: 1 crystal for 20 adena""");
    }

    @Test
    void goodsOfOneDeal_shouldBeCountedTogether() {
        deals.add(Deal.certain("trader", Map.of(Deal.ADENA, 110.0), Map.of(SWORD, 1.0, CRYSTAL, 1.0)));

        assertThat(certain()).singleElement().asString().startsWith("110 adena become 120, 10 more:");
    }

    @Test
    void aCircle_shouldBeTold_whenARoundLeavesMoreOfAThing() {
        deals.add(Deal.certain("smith", Map.of(SWORD, 2.0), Map.of(BOX, 3.0)));
        deals.add(Deal.certain("trader", Map.of(BOX, 2.0), Map.of(SWORD, 2.0)));

        assertThat(certain()).containsExactly("""
                each round of this circle leaves more:
                    smith: 2 sword for 3 box
                    trader: 2 box for 2 sword""");
    }

    @Test
    void aProfitThatNeedsAnother_shouldBeLeftOut() {
        deals.add(Deal.certain("trader", Map.of(Deal.ADENA, 10.0), Map.of(SWORD, 1.0)));
        deals.add(Deal.certain("smith", Map.of(SWORD, 1.0, BOX, 1.0), Map.of(CRYSTAL, 5.4)));

        assertThat(certain()).singleElement().asString().contains("trader: 10 adena for 1 sword");
    }

    @Test
    void thingsThatPayOnlyTogether_shouldBeTold() {
        deals.add(Deal.certain("smith", Map.of(SWORD, 1.0, BOX, 1.0), Map.of(CRYSTAL, 6.0)));

        assertThat(certain()).isNotEmpty();
    }

    @Test
    void aChance_shouldPayOnAverageOnly() {
        deals.add(Deal.chance("box", Map.of(BOX, 1.0), Map.of(SWORD, 0.2)));

        assertThat(certain()).isEmpty();
        assertThat(onAverage()).containsExactly("""
                10 adena become 20, 10 more:
                    grocer: 10 adena for 1 box
                    box: 1 box for 0.20 sword
                    merchant: 1 sword for 100 adena""");
    }

    private List<String> certain() {
        return ProfitSearch.certain(deals, ProfitSearchTest::name);
    }

    private List<String> onAverage() {
        return ProfitSearch.onAverage(deals, ProfitSearchTest::name);
    }

    private static String name(int itemId) {
        return List.of("adena", "sword", "crystal", "box").get(itemId);
    }

    private static Deal shop(String where, double price, Thing thing) {
        return Deal.certain(where, Map.of(Deal.ADENA, price), Map.of(thing, 1.0));
    }

    private static Deal sale(Thing thing, double price) {
        return Deal.certain("merchant", Map.of(thing, 1.0), Map.of(Deal.ADENA, price));
    }
}
