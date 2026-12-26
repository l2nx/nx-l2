/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.xml.IXmlReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Old Golden and Old Crystal Spice feed only beasts that no spawn brings into the world. */
class OldSpiceBuyListsTest {
    private static final Path BUY_LISTS = Path.of("data/buylists");
    private static final String OLD_GOLDEN_SPICE = "6643";
    private static final String OLD_CRYSTAL_SPICE = "6644";

    @Test
    void shippedBuyLists_shouldSellNoOldSpice() throws IOException {
        try (Stream<Path> files = Files.list(BUY_LISTS)) {
            final List<Path> lists =
                    files.filter(file -> file.toString().endsWith(".xml")).toList();

            assertThat(lists)
                    .isNotEmpty()
                    .allSatisfy(list -> assertThat(itemsOf(list)).doesNotContain(OLD_GOLDEN_SPICE, OLD_CRYSTAL_SPICE));
        }
    }

    private static List<String> itemsOf(Path list) {
        final NodeList items = IXmlReader.parseXml(list.toFile()).getElementsByTagName("item");
        return IntStream.range(0, items.getLength())
                .mapToObj(index -> ((Element) items.item(index)).getAttribute("id"))
                .toList();
    }
}
