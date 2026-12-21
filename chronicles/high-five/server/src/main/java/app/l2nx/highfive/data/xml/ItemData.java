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

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.util.DocumentItem;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * This class serves as a container for all item templates in the game.
 */
@Slf4j
@Component
public class ItemData {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static ItemData instance;

    @Getter
    private ItemTemplate[] allItems;

    private Map<Integer, EtcItem> etcItems;
    private Map<Integer, Armor> armors;
    private Map<Integer, Weapon> weapons;

    public ItemData() {
        instance = this;
    }

    private static List<ItemTemplate> parseItems(File file) {
        final DocumentItem document = new DocumentItem(file);
        document.parse();
        return document.getItemList();
    }

    private void processDirectory(String dirName, List<File> list) {
        final File dir = new File(ServerConfig.DATAPACK_ROOT, dirName);
        if (!dir.exists()) {
            log.warn("Directory {} does not exist.", dir.getAbsolutePath());
            return;
        }

        final File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().toLowerCase().endsWith(".xml")) {
                    list.add(file);
                }
            }
        }
    }

    public void load() {
        final List<File> itemFiles = new ArrayList<>();
        processDirectory("data/stats/items", itemFiles);
        if (GeneralConfig.CUSTOM_ITEMS_LOAD) {
            processDirectory("data/stats/items/custom", itemFiles);
        }

        int highestId = 0;
        final Map<Integer, EtcItem> loadingEtcItems = new HashMap<>();
        final Map<Integer, Armor> loadingArmors = new HashMap<>();
        final Map<Integer, Weapon> loadingWeapons = new HashMap<>();

        // In file order, so an item defined twice ends as the later file has it.
        final List<ItemTemplate> items = new ArrayList<>();
        IXmlReader.parseAll(itemFiles, ItemData::parseItems, (file, parsed) -> items.addAll(parsed));

        // Process each loaded item and organize them into their respective collections.
        for (ItemTemplate item : items) {
            if (highestId < item.getId()) {
                highestId = item.getId();
            }

            if (item instanceof EtcItem) {
                loadingEtcItems.put(item.getId(), (EtcItem) item);
            } else if (item instanceof Armor) {
                loadingArmors.put(item.getId(), (Armor) item);
            } else {
                loadingWeapons.put(item.getId(), (Weapon) item);
            }
        }

        final List<Integer> incompleteLures = loadingEtcItems.values().stream()
                .filter(item -> (item.getItemType() == EtcItemType.LURE)
                        && ((item.getGutsCheckMultiplier() <= 0)
                                || item.getFishGroups().isEmpty()))
                .map(EtcItem::getId)
                .sorted()
                .toList();
        if (!incompleteLures.isEmpty()) {
            throw new IllegalStateException(
                    "Lures without a positive guts_check_multiplier or valid fish_groups weights: " + incompleteLures);
        }

        // Log the highest item ID and create a fast lookup array based on this value.
        log.info("Highest item id used: {}", highestId);
        final ItemTemplate[] loadingAllItems = new ItemTemplate[highestId + 1];

        // Populate the fast lookup table with items from each category.
        for (Armor item : loadingArmors.values()) {
            loadingAllItems[item.getId()] = item;
        }

        for (Weapon item : loadingWeapons.values()) {
            loadingAllItems[item.getId()] = item;
        }

        for (EtcItem item : loadingEtcItems.values()) {
            loadingAllItems[item.getId()] = item;
        }

        allItems = loadingAllItems;
        // Views, not Map.copyOf: copyOf iteration order differs per JVM run.
        etcItems = Collections.unmodifiableMap(loadingEtcItems);
        armors = Collections.unmodifiableMap(loadingArmors);
        weapons = Collections.unmodifiableMap(loadingWeapons);

        log.info("Loaded {} etc items.", etcItems.size());
        log.info("Loaded {} armor items.", armors.size());
        log.info("Loaded {} weapon items.", weapons.size());
        log.info("Loaded {} items in total.", (etcItems.size() + armors.size() + weapons.size()));
    }

    public void reload() {
        load();
        EnchantItemHPBonusData.getInstance().attachToArmors();
    }

    /**
     * Returns the item template corresponding to the specified item ID.
     * @param id the ID of the item to retrieve
     * @return the {@link ItemTemplate} associated with the specified ID, or {@code null} if the ID is out of bounds
     */
    public ItemTemplate getTemplate(int id) {
        if ((id >= allItems.length) || (id < 0)) {
            return null;
        }

        return allItems[id];
    }

    /**
     * Returns a set of all armor item IDs available in the collection.
     * @return a {@link Set} of integers representing the IDs of all armors
     */
    public Set<Integer> getAllArmorsId() {
        return armors.keySet();
    }

    /**
     * Returns a collection of all armor items.
     * @return a {@link Collection} of {@link Armor} objects representing all loaded armor items
     */
    public Collection<Armor> getAllArmors() {
        return armors.values();
    }

    /**
     * Returns a set of all weapon item IDs available in the collection.
     * @return a {@link Set} of integers representing the IDs of all weapons
     */
    public Set<Integer> getAllWeaponsId() {
        return weapons.keySet();
    }

    /**
     * Returns a collection of all weapon items.
     * @return a {@link Collection} of {@link Weapon} objects representing all loaded weapon items
     */
    public Collection<Weapon> getAllWeapons() {
        return weapons.values();
    }

    /**
     * Returns a set of all miscellaneous item IDs (non-armor, non-weapon items) available in the collection.
     * @return a {@link Set} of integers representing the IDs of all miscellaneous items
     */
    public Set<Integer> getAllEtcItemsId() {
        return etcItems.keySet();
    }

    /**
     * Returns a collection of all miscellaneous items (non-armor, non-weapon items).
     * @return a {@link Collection} of {@link EtcItem} objects representing all loaded miscellaneous items
     */
    public Collection<EtcItem> getAllEtcItems() {
        return etcItems.values();
    }

    /**
     * Returns the size of the item template array.
     * @return the length of the {@link ItemTemplate} array, representing the maximum item ID + 1
     */
    public int getArraySize() {
        return allItems.length;
    }

    public static ItemData getInstance() {
        final ItemData current = instance;
        if (current == null) {
            throw new IllegalStateException("ItemData is used before the Spring context created it.");
        }

        return current;
    }
}
