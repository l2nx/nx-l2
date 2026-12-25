/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.prices;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.ConfigReader;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.IOException;
import java.util.List;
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
    private static final boolean CUSTOM_ITEMS = GeneralConfig.CUSTOM_ITEMS_LOAD;
    private static final boolean CUSTOM_MULTISELLS = GeneralConfig.CUSTOM_MULTISELL_LOAD;
    private static final boolean CUSTOM_BUYLISTS = GeneralConfig.CUSTOM_BUYLIST_LOAD;
    private static final int[] NOT_ENCHANTABLE = PlayerConfig.ENCHANT_BLACKLIST;

    private static ChangedSetting<?> shop;

    @BeforeAll
    static void takeTheSettingsOfTheDatapack() {
        final ConfigReader general = new ConfigReader("config/General.ini");
        GeneralConfig.CUSTOM_ITEMS_LOAD = general.getBoolean("CustomItemsLoad", false);
        GeneralConfig.CUSTOM_MULTISELL_LOAD = general.getBoolean("CustomMultisellLoad", false);
        GeneralConfig.CUSTOM_BUYLIST_LOAD = general.getBoolean("CustomBuyListLoad", false);
        // Else the server would raise a price that is too low, and the list would keep it.
        shop = ChangedSetting.of(GameSettings.SHOP, "prices-raised=false");
        PlayerConfig.ENCHANT_BLACKLIST = new int[0];
        WorldLoopExtension.runInPass(() -> {
            new ItemData().load();
            // A test before this one may have loaded the lists without items: then there are none.
            final MultisellData lists = MultisellData.getInstance();
            lists.swap(lists.read());
        });
    }

    @AfterAll
    static void restore() {
        GeneralConfig.CUSTOM_ITEMS_LOAD = CUSTOM_ITEMS;
        GeneralConfig.CUSTOM_MULTISELL_LOAD = CUSTOM_MULTISELLS;
        GeneralConfig.CUSTOM_BUYLIST_LOAD = CUSTOM_BUYLISTS;
        shop.close();
        PlayerConfig.ENCHANT_BLACKLIST = NOT_ENCHANTABLE;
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
