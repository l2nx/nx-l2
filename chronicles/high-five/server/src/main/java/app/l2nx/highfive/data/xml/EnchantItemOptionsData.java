/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.options.EnchantOptions;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

/**
 * @author UnAfraid, Mobius
 */
@Slf4j
public class EnchantItemOptionsData implements IXmlReader {
    private Map<Integer, Map<Integer, EnchantOptions>> data = Map.of();
    private Map<Integer, Map<Integer, EnchantOptions>> loadingData;

    protected EnchantItemOptionsData() {
        load();
    }

    @Override
    public void load() {
        loadingData = new HashMap<>();
        parseDatapackFile("data/EnchantItemOptions.xml");
        data = loadingData.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> Map.copyOf(entry.getValue())));
        loadingData = null;
    }

    @Override
    public void parseDocument(Document document, File file) {
        int counter = 0;
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                ITEM:
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("item".equalsIgnoreCase(d.getNodeName())) {
                        final int itemId = parseInteger(d.getAttributes(), "id");
                        final ItemTemplate template = ItemData.getInstance().getTemplate(itemId);
                        if (template == null) {
                            log.warn("Could not find item template for id {}", itemId);
                            continue ITEM;
                        }

                        for (Node cd = d.getFirstChild(); cd != null; cd = cd.getNextSibling()) {
                            if ("options".equalsIgnoreCase(cd.getNodeName())) {
                                final EnchantOptions op = new EnchantOptions(parseInteger(cd.getAttributes(), "level"));
                                for (byte i = 0; i < 3; i++) {
                                    final Node att = cd.getAttributes().getNamedItem("option" + (i + 1));
                                    if ((att != null) && StringUtils.isNumeric(att.getNodeValue())) {
                                        final int id = parseInteger(att);
                                        if (OptionData.getInstance().getOptions(id) == null) {
                                            log.warn("Could not find option {} for item {}", id, template);
                                            continue ITEM;
                                        }

                                        loadingData
                                                .computeIfAbsent(itemId, key -> new HashMap<>())
                                                .putIfAbsent(op.getLevel(), op);

                                        op.setOption(i, id);
                                    }
                                }

                                counter++;
                            }
                        }
                    }
                }
            }
        }

        log.info("Loaded {} items and {} options.", loadingData.size(), counter);
    }

    /**
     * @param itemId
     * @param enchantLevel
     * @return enchant effects information.
     */
    public EnchantOptions getOptions(int itemId, int enchantLevel) {
        final Map<Integer, EnchantOptions> levelMap = data.get(itemId);
        return (levelMap != null) ? levelMap.get(enchantLevel) : null;
    }

    /**
     * @param item
     * @return enchant effects information.
     */
    public EnchantOptions getOptions(Item item) {
        return item != null ? getOptions(item.getId(), item.getEnchantLevel()) : null;
    }

    /**
     * Gets the single instance of EnchantOptionsData.
     * @return single instance of EnchantOptionsData
     */
    public static EnchantItemOptionsData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final EnchantItemOptionsData INSTANCE = new EnchantItemOptionsData();
    }
}
