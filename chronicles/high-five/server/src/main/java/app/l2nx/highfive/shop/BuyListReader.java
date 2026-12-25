/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.shop;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

@Slf4j
@RequiredArgsConstructor
class BuyListReader implements IXmlReader {
    private static final Pattern XML_FILE_PATTERN = Pattern.compile("\\d+\\.xml");

    private final Map<Integer, BuyListHolder> lists = new HashMap<>();
    private final List<Product> limited = new ArrayList<>();
    private final boolean refusesBadFiles;

    BuyLists read() {
        load();
        return new BuyLists(Map.copyOf(lists), List.copyOf(limited));
    }

    @Override
    public void load() {
        parseDatapackDirectory("data/buylists", false);
        // The lists of an operator, who may have none.
        if (GeneralConfig.CUSTOM_BUYLIST_LOAD && new File("data/buylists/custom").isDirectory()) {
            parseDatapackDirectory("data/buylists/custom", false);
        }
    }

    @Override
    public boolean refusesBadFiles() {
        return refusesBadFiles;
    }

    @Override
    public void parseDocument(Document document, File file) {
        final int buyListId = Integer.parseInt(file.getName().replace(".xml", ""));
        for (Node node = document.getFirstChild(); node != null; node = node.getNextSibling()) {
            if ("list".equalsIgnoreCase(node.getNodeName())) {
                final BuyListHolder buyList = new BuyListHolder(buyListId);
                for (Node list_node = node.getFirstChild(); list_node != null; list_node = list_node.getNextSibling()) {
                    if ("item".equalsIgnoreCase(list_node.getNodeName())) {
                        int itemId = -1;
                        long price = -1;
                        long restockDelay = -1;
                        long count = -1;
                        final NamedNodeMap attrs = list_node.getAttributes();
                        Node attr = attrs.getNamedItem("id");
                        itemId = Integer.parseInt(attr.getNodeValue());
                        attr = attrs.getNamedItem("price");
                        if (attr != null) {
                            price = Long.parseLong(attr.getNodeValue());
                        }

                        attr = attrs.getNamedItem("restock_delay");
                        if (attr != null) {
                            restockDelay = Long.parseLong(attr.getNodeValue());
                        }

                        attr = attrs.getNamedItem("count");
                        if (attr != null) {
                            count = Long.parseLong(attr.getNodeValue());
                        }

                        final ItemTemplate item = ItemData.getInstance().getTemplate(itemId);
                        if (item != null) {
                            final int sellPrice = item.getReferencePrice() / 2;
                            if (GameSettings.SHOP.get().pricesRaised()
                                    && (price > -1)
                                    && (sellPrice > price)
                                    && (buyList.getNpcsAllowed() != null)) {
                                log.warn(
                                        "Buy price {} is less than sell price {} for ItemID:{} of buylist {}.",
                                        price,
                                        sellPrice,
                                        itemId,
                                        buyList.getListId());
                                price = sellPrice;
                            }
                            final Product product = new Product(buyList.getListId(), item, price, restockDelay, count);
                            buyList.addProduct(product);
                            if (count > -1) {
                                limited.add(product);
                            }
                        } else {
                            log.warn(
                                    "Item not found. BuyList:{} ItemID:{} File:{}",
                                    buyList.getListId(),
                                    itemId,
                                    file.getName());
                        }
                    } else if ("npcs".equalsIgnoreCase(list_node.getNodeName())) {
                        for (Node npcs_node = list_node.getFirstChild();
                                npcs_node != null;
                                npcs_node = npcs_node.getNextSibling()) {
                            if ("npc".equalsIgnoreCase(npcs_node.getNodeName())) {
                                buyList.addAllowedNpc(Integer.parseInt(npcs_node.getTextContent()));
                            }
                        }
                    }
                }

                lists.put(buyList.getListId(), buyList);
            }
        }
    }

    @Override
    public boolean isValidXmlFile(File file) {
        return (file != null)
                && file.isFile()
                && XML_FILE_PATTERN
                        .matcher(file.getName().toLowerCase(Locale.ROOT))
                        .matches();
    }
}
