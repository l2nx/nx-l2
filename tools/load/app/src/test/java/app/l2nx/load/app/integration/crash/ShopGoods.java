/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the merchant of {@link ShopClient} sells in this test, instead of its own list. */
final class ShopGoods {
    static final int LIST = 3_142_600;

    /** Does not stack. */
    static final int NECKLACE = 907;

    static final int BOOK = 1_514;
    /** Its stock lasts for all rounds. */
    static final int LIMITED_BOOK = 1_515;
    /** One piece of each; two want it at once. */
    static final List<Integer> LAST_PIECES = List.of(1_521, 1_523, 1_534, 1_535, 1_537, 1_856);

    private static final long PRICE_OF_A_NECKLACE = 3_600;
    private static final long PRICE_OF_A_BOOK = 800;
    private static final long LIMITED_BOOKS = 100_000;
    /** Longer than any run. */
    private static final int RESTOCK_MINUTES = 1_000;

    /** With a limited stock, how many the merchant has at first. */
    Map<Integer, Long> limited() {
        final Map<Integer, Long> limited = new HashMap<>();
        limited.put(LIMITED_BOOK, LIMITED_BOOKS);
        LAST_PIECES.forEach(template -> limited.put(template, 1L));
        return Map.copyOf(limited);
    }

    /** Without taxes; what is none of the goods is worth nothing. */
    long priceOf(int template) {
        if (template == NECKLACE) {
            return PRICE_OF_A_NECKLACE;
        }
        return template == BOOK || limited().containsKey(template) ? PRICE_OF_A_BOOK : 0;
    }

    /** The server reads its own lists first, then those of this folder, which take their place. */
    void write(Path gameDistribution) throws IOException {
        final StringBuilder list = new StringBuilder("""
            <?xml version="1.0" encoding="UTF-8"?>
            <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="../../xsd/buylist.xsd">
                <npcs><npc>%d</npc></npcs>
                <item id="%d" />
                <item id="%d" />
            """.formatted(ShopClient.MERCHANT, NECKLACE, BOOK));
        limited()
                .forEach((template, count) -> list.append("    <item id=\"%d\" count=\"%d\" restock_delay=\"%d\" />\n"
                        .formatted(template, count, RESTOCK_MINUTES)));
        final Path file = gameDistribution.resolve("data/buylists/custom/" + LIST + ".xml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, list.append("</list>\n"), StandardCharsets.UTF_8);
    }
}
