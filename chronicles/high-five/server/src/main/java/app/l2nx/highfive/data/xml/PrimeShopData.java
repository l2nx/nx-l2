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

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.holders.PrimeShopProductHolder;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * @author Mobius
 */
@Slf4j
public class PrimeShopData implements IXmlReader {
    private Map<Integer, PrimeShopProductHolder> products = Map.of();
    private Map<Integer, PrimeShopProductHolder> loadingProducts;

    protected PrimeShopData() {
        load();
    }

    @Override
    public void load() {
        if (!GeneralConfig.ENABLE_PRIME_SHOP) {
            products = Map.of();
            return;
        }

        loadingProducts = new HashMap<>();
        parseDatapackFile("data/PrimeShop.xml");
        // A view, not Map.copyOf: the product list packet keeps an order independent of the JVM run.
        products = Collections.unmodifiableMap(loadingProducts);
        loadingProducts = null;
    }

    @Override
    public void parseDocument(Document document, File file) {
        NamedNodeMap attrs;
        Node att;
        StatSet set = null;
        for (Node a = document.getFirstChild(); a != null; a = a.getNextSibling()) {
            if ("list".equalsIgnoreCase(a.getNodeName())) {
                for (Node b = a.getFirstChild(); b != null; b = b.getNextSibling()) {
                    if ("product".equalsIgnoreCase(b.getNodeName())) {
                        attrs = b.getAttributes();
                        set = new StatSet();
                        for (int i = 0; i < attrs.getLength(); i++) {
                            att = attrs.item(i);
                            set.set(att.getNodeName(), att.getNodeValue());
                        }

                        final PrimeShopProductHolder product = new PrimeShopProductHolder(
                                set.getInt("id"),
                                set.getInt("category"),
                                set.getInt("points"),
                                set.getInt("item"),
                                set.getInt("count"));
                        loadingProducts.put(set.getInt("id"), product);
                    }
                }
            }
        }

        log.info("Loaded {} products.", loadingProducts.size());
    }

    public Collection<PrimeShopProductHolder> getAllItems() {
        return products.values();
    }

    public PrimeShopProductHolder getProduct(int id) {
        return products.get(id);
    }

    public static PrimeShopData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final PrimeShopData INSTANCE = new PrimeShopData();
    }
}
