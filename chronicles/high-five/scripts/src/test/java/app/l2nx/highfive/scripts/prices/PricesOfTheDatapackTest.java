/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.prices;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.enchant.EnchantSettings;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Nobody gets more adena out of the prices of the datapack than they put in, whatever they buy, exchange, make or break
 * on the way. A failure tells the way step by step: raise the price of one of its deals.
 */
// The data are loaded into static singletons, by static settings.
@Isolated
@ExtendWith(WorldLoopExtension.class)
class PricesOfTheDatapackTest {
    private static ChangedSetting<?> datapack;
    private static ChangedSetting<?> shop;
    private static ChangedSetting<?> enchanting;

    @BeforeAll
    static void takeTheSettingsOfTheDatapack() {
        datapack = ChangedSetting.of(GameSettings.DATAPACK);
        // Else the server would raise a price that is too low, and the list would keep it.
        shop = ChangedSetting.of(GameSettings.SHOP, "prices-raised=false");
        enchanting = ChangedSetting.of(GameSettings.ENCHANT, new EnchantSettings(Set.of(), true));
        WorldLoopExtension.runInPass(() -> {
            new ItemData().load();
            // A test before this one may have loaded the lists without items: then there are none.
            final MultisellData lists = MultisellData.getInstance();
            lists.swap(lists.read());
        });
    }

    @AfterAll
    static void restore() {
        datapack.close();
        shop.close();
        enchanting.close();
    }

    @ParameterizedTest(name = "with the shops of the community board: {0}")
    @ValueSource(booleans = {false, true})
    void noWay_shouldLeaveMoreAdena(boolean withBoard) {
        final List<Deal> deals = WorldLoopExtension.callInPass(() -> read(withBoard));

        assertThat(deals)
                .extracting(deal -> deal.where().split(" ")[0])
                .contains(
                        "shop",
                        "multisell",
                        "crystallizer",
                        "enchanting",
                        "recipe",
                        "box",
                        "manor",
                        "priest",
                        "merchant");
        assertThat(ProfitSearch.certain(deals, DealsOfTheDatapack::name)).isEmpty();
        assertThat(ProfitSearch.onAverage(deals, DealsOfTheDatapack::name)).isEmpty();
    }

    private static List<Deal> read(boolean withBoard) {
        try {
            return DealsOfTheDatapack.read(withBoard);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
