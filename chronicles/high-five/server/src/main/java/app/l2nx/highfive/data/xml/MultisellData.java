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
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.config.ConfigLoader;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.multisell.Entry;
import app.l2nx.highfive.mechanics.multisell.Ingredient;
import app.l2nx.highfive.mechanics.multisell.ListContainer;
import app.l2nx.highfive.shop.Points;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.DOMException;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

@Slf4j
public class MultisellData implements IXmlReader {
    private static final Pattern XML_FILE_PATTERN = Pattern.compile("\\d+\\.xml");

    private Map<Integer, ListContainer> entries = Map.of();
    private Map<Integer, ListContainer> loadingEntries;

    protected MultisellData() {
        load();
    }

    @Override
    public void load() {
        loadingEntries = new HashMap<>();
        parseDatapackDirectory("data/multisell", false);
        if (GeneralConfig.CUSTOM_MULTISELL_LOAD) {
            parseDatapackDirectory("data/multisell/custom", false);
        }

        entries = Map.copyOf(loadingEntries);
        loadingEntries = null;

        verify();
        log.info("Loaded {} multisell lists.", entries.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        try {
            final int id = Integer.parseInt(file.getName().replace(".xml", ""));
            int entryId = 1;
            Node att;
            final ListContainer list = new ListContainer(id);
            for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
                if ("list".equalsIgnoreCase(n.getNodeName())) {
                    att = n.getAttributes().getNamedItem("applyTaxes");
                    list.setApplyTaxes((att != null) && Boolean.parseBoolean(att.getNodeValue()));
                    att = n.getAttributes().getNamedItem("useRate");
                    if (att != null) {
                        try {
                            list.setUseRate(Double.parseDouble(att.getNodeValue()));
                            if (list.getUseRate() <= 1e-6) {
                                throw new NumberFormatException("The value cannot be 0"); // threat 0 as invalid value
                            }
                        } catch (NumberFormatException e) {
                            try {
                                list.setUseRate(ConfigLoader.class
                                        .getField(att.getNodeValue())
                                        .getDouble(ConfigLoader.class));
                            } catch (Exception e1) {
                                log.warn("{}{}", e1.getMessage(), document.getLocalName());
                                list.setUseRate(1.0);
                            }
                        } catch (DOMException e) {
                            log.warn("{}{}", e.getMessage(), document.getLocalName());
                        }
                    }

                    att = n.getAttributes().getNamedItem("maintainEnchantment");
                    list.setMaintainEnchantment((att != null) && Boolean.parseBoolean(att.getNodeValue()));
                    for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                        if ("item".equalsIgnoreCase(d.getNodeName())) {
                            final Entry e = parseEntry(d, entryId++, list);
                            list.getEntries().add(e);
                        } else if ("npcs".equalsIgnoreCase(d.getNodeName())) {
                            for (Node b = d.getFirstChild(); b != null; b = b.getNextSibling()) {
                                if ("npc".equalsIgnoreCase(b.getNodeName())) {
                                    list.allowNpc(Integer.parseInt(b.getTextContent()));
                                }
                            }
                        }
                    }
                }
            }

            loadingEntries.put(id, list);
        } catch (Exception e) {
            log.error("Error in file {}", file, e);
        }
    }

    @Override
    public boolean isValidXmlFile(File file) {
        return (file != null)
                && file.isFile()
                && XML_FILE_PATTERN.matcher(file.getName().toLowerCase()).matches();
    }

    private Entry parseEntry(Node node, int entryId, ListContainer list) {
        Node n = node;
        final Node first = n.getFirstChild();
        final Entry entry = new Entry(entryId);
        NamedNodeMap attrs;
        Node att;
        StatSet set;
        for (n = first; n != null; n = n.getNextSibling()) {
            if ("ingredient".equalsIgnoreCase(n.getNodeName())) {
                attrs = n.getAttributes();
                set = new StatSet();
                for (int i = 0; i < attrs.getLength(); i++) {
                    att = attrs.item(i);
                    set.set(att.getNodeName(), att.getNodeValue());
                }

                entry.addIngredient(new Ingredient(set));
            } else if ("production".equalsIgnoreCase(n.getNodeName())) {
                attrs = n.getAttributes();
                set = new StatSet();
                for (int i = 0; i < attrs.getLength(); i++) {
                    att = attrs.item(i);
                    set.set(att.getNodeName(), att.getNodeValue());
                }

                entry.addProduct(new Ingredient(set));
            }
        }

        // Check if buy price is lower than sell price.
        // Only applies when there is only one ingredient and it is adena.
        if (GeneralConfig.CORRECT_PRICES
                && (entry.getIngredients().size() == 1)
                && (entry.getProducts().size() == 1)) {
            final Ingredient ingredient = entry.getIngredients().get(0);
            if (ingredient.getItemId() == 57) {
                long totalPrice = 0;
                for (Ingredient product : entry.getProducts()) {
                    final ItemTemplate template = ItemData.getInstance().getTemplate(product.getItemId());
                    if (template == null) {
                        continue;
                    }

                    totalPrice += (product.getItemCount() * (template.getReferencePrice() / 2));
                }

                final long adenaCount = ingredient.getItemCount();
                if (totalPrice > adenaCount) {
                    ingredient.setItemCount(totalPrice);
                    log.warn(
                            "Buy price {} is less than sell price {} at entry {} of multisell {}.",
                            adenaCount,
                            totalPrice,
                            entryId,
                            list.getListId());
                }
            }
        }

        return entry;
    }

    /** @return {@code null} when there is none */
    public ListContainer getList(int listId) {
        return entries.get(listId);
    }

    private void verify() {
        ListContainer list;
        final Iterator<ListContainer> iter = entries.values().iterator();
        while (iter.hasNext()) {
            list = iter.next();
            for (Entry ent : list.getEntries()) {
                for (Ingredient ing : ent.getIngredients()) {
                    if (!verifyIngredient(ing)) {
                        log.warn(
                                "Can't find ingredient with itemId: {} in list: {}", ing.getItemId(), list.getListId());
                    }
                }

                for (Ingredient ing : ent.getProducts()) {
                    if (!verifyIngredient(ing)) {
                        log.warn("Can't find product with itemId: {} in list: {}", ing.getItemId(), list.getListId());
                    }
                }
            }
        }
    }

    private static boolean verifyIngredient(Ingredient ing) {
        return (Points.of(ing.getItemId()) != null) || (ing.getTemplate() != null);
    }

    public static MultisellData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final MultisellData INSTANCE = new MultisellData();
    }
}
