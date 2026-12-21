/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.stats.functions.FuncTemplate;
import app.l2nx.highfive.mechanics.stats.functions.StatFunction;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

/**
 * This class holds the Enchant HP Bonus Data.
 * @author MrPoke, Zoey76
 */
@Slf4j
public class EnchantItemHPBonusData implements IXmlReader {
    private Map<CrystalType, List<Integer>> armorHPBonuses = Map.of();
    private Map<CrystalType, List<Integer>> loadingArmorHPBonuses;

    private static final float FULL_ARMOR_MODIFIER = 1.5f; // TODO: Move it to config!

    /**
     * Instantiates a new enchant hp bonus data.
     */
    protected EnchantItemHPBonusData() {
        load();
        attachToArmors();
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("enchantHP".equalsIgnoreCase(d.getNodeName())) {
                        final List<Integer> bonuses = new ArrayList<>(12);
                        for (Node e = d.getFirstChild(); e != null; e = e.getNextSibling()) {
                            if ("bonus".equalsIgnoreCase(e.getNodeName())) {
                                bonuses.add(Integer.parseInt(e.getTextContent()));
                            }
                        }

                        loadingArmorHPBonuses.put(
                                parseEnum(d.getAttributes(), CrystalType.class, "grade"), List.copyOf(bonuses));
                    }
                }
            }
        }
    }

    @Override
    public void load() {
        loadingArmorHPBonuses = new EnumMap<>(CrystalType.class);
        parseDatapackFile("data/stats/enchantHPBonus.xml");
        armorHPBonuses = Collections.unmodifiableMap(loadingArmorHPBonuses);
        loadingArmorHPBonuses = null;
        log.info("Loaded {} enchant HP bonuses.", armorHPBonuses.size());
    }

    /**
     * Call once per item load: attaching again on a bonuses-only reload would stack a second function and double the
     * bonus.
     */
    void attachToArmors() {
        final ItemData it = ItemData.getInstance();
        final Collection<Integer> armorIds = it.getAllArmorsId();
        for (Integer itemId : armorIds) {
            final ItemTemplate item = it.getTemplate(itemId);
            if ((item != null) && (item.getCrystalType() != CrystalType.NONE)) {
                switch (item.getBodyPart()) {
                    case BodyPart.CHEST:
                    case BodyPart.FEET:
                    case BodyPart.GLOVES:
                    case BodyPart.HEAD:
                    case BodyPart.LEGS:
                    case BodyPart.BACK:
                    case BodyPart.FULL_ARMOR:
                    case BodyPart.UNDERWEAR:
                    case BodyPart.L_HAND:
                    case BodyPart.BELT: {
                        item.attach(new FuncTemplate(null, null, StatFunction.ENCHANTHP.getName(), -1, Stat.MAX_HP, 0));
                        break;
                    }
                    default: {
                        break;
                    }
                }
            }
        }
    }

    /**
     * Gets the HP bonus.
     * @param item the item
     * @return the HP bonus
     */
    public int getHPBonus(Item item) {
        final List<Integer> values = armorHPBonuses.get(item.getTemplate().getCrystalTypePlus());
        if ((values == null) || values.isEmpty() || (item.getOlyEnchantLevel() <= 0)) {
            return 0;
        }

        final int bonus = values.get(Math.min(item.getOlyEnchantLevel(), values.size()) - 1);
        if (item.getTemplate().getBodyPart() == BodyPart.FULL_ARMOR) {
            return (int) (bonus * FULL_ARMOR_MODIFIER);
        }

        return bonus;
    }

    /**
     * Gets the single instance of EnchantHPBonusData.
     * @return single instance of EnchantHPBonusData
     */
    public static EnchantItemHPBonusData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final EnchantItemHPBonusData INSTANCE = new EnchantItemHPBonusData();
    }
}
