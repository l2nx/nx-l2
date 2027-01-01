/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.util.StatSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** The marks {@link ItemTemplate} gives by the id of an item, compared with the names in the datapack. */
class ItemTemplateMarksTest {
    @Test
    void isPvpItem_shouldBeTrue_forExactlyTheItemsNamedSo() throws IOException {
        final List<ItemTemplate> items = itemsOfTheDatapack();

        final List<Integer> named = items.stream()
                .filter(item -> item.getName().contains("{PvP}"))
                .map(ItemTemplate::getId)
                .toList();
        final List<Integer> marked = items.stream()
                .filter(ItemTemplate::isPvpItem)
                .map(ItemTemplate::getId)
                .toList();

        assertThat(marked).isNotEmpty().containsExactlyInAnyOrderElementsOf(named);
    }

    private static List<ItemTemplate> itemsOfTheDatapack() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("data/stats/items"))) {
            return files.filter(file -> file.toString().endsWith(".xml"))
                    .flatMap(ItemTemplateMarksTest::itemsOf)
                    .toList();
        }
    }

    private static Stream<ItemTemplate> itemsOf(Path file) {
        final NodeList items = IXmlReader.parseXml(file.toFile()).getElementsByTagName("item");
        return IntStream.range(0, items.getLength())
                .mapToObj(items::item)
                .map(Element.class::cast)
                .map(item -> new EtcItem(
                        new StatSet(Map.of("item_id", item.getAttribute("id"), "name", item.getAttribute("name")))));
    }
}
