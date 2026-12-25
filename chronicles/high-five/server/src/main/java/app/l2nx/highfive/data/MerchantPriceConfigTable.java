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
package app.l2nx.highfive.data;

import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;

/**
 * @author KenM
 */
@Slf4j
public class MerchantPriceConfigTable implements IXmlReader {

    public static MerchantPriceConfigTable getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private Map<Integer, MerchantPriceConfig> mpcs = Map.of();
    private MerchantPriceConfig defaultMpc;

    public MerchantPriceConfig getMerchantPriceConfig(Merchant npc) {
        for (MerchantPriceConfig mpc : mpcs.values()) {
            if (ZoneManager.getInstance().getRegion(npc).containsZone(mpc.getZoneId())) {
                return mpc;
            }
        }

        return defaultMpc;
    }

    public MerchantPriceConfig getMerchantPriceConfig(int id) {
        return mpcs.get(id);
    }

    @Override
    public void load() {
        parseFile(new File(ServerConfig.DATAPACK_ROOT, "data/MerchantPriceConfig.xml"));
        log.info("Loaded {} merchant price configs.", mpcs.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        final Map<Integer, MerchantPriceConfig> loading = new HashMap<>();
        forEach(document, "merchantPriceConfig", list -> {
            forEach(list, "priceConfig", node -> {
                final NamedNodeMap attributes = node.getAttributes();
                final int id = parseInteger(attributes, "id");
                putOnce(
                        loading,
                        id,
                        new MerchantPriceConfig(
                                id,
                                parseString(attributes, "name"),
                                parseInteger(attributes, "baseTax"),
                                parseInteger(attributes, "castleId", -1),
                                parseInteger(attributes, "zoneId", -1)));
            });

            final int defaultId = parseInteger(list.getAttributes(), "defaultPriceConfig");
            defaultMpc = loading.get(defaultId);
            if (defaultMpc == null) {
                throw new IllegalArgumentException("defaultPriceConfig names " + defaultId + ", which is not there");
            }
        });
        // A view, not Map.copyOf: the first zone match of a merchant keeps an order independent of the JVM run.
        mpcs = Collections.unmodifiableMap(loading);
    }

    public void updateReferences() {
        for (MerchantPriceConfig mpc : mpcs.values()) {
            mpc.updateReferences();
        }
    }

    public static class MerchantPriceConfig {
        @Getter
        private final int id;

        @Getter
        private final String name;

        @Getter
        private final int baseTax;

        private final int castleId;
        private Castle castle;

        @Getter
        private final int zoneId;

        public MerchantPriceConfig(int id, String name, int baseTax, int castleId, int zoneId) {
            this.id = id;
            this.name = name;
            this.baseTax = baseTax;
            this.castleId = castleId;
            this.zoneId = zoneId;
        }

        /**
         * @return Returns the castle.
         */
        public Castle getCastle() {
            return castle;
        }

        public boolean hasCastle() {
            return castle != null;
        }

        public int getTotalTax() {
            return hasCastle() ? (castle.getTaxPercent() + baseTax) : baseTax;
        }

        public void updateReferences() {
            if (castleId > 0) {
                castle = CastleManager.getInstance().getCastleById(castleId);
            }
        }
    }

    private static class SingletonHolder {
        protected static final MerchantPriceConfigTable INSTANCE = new MerchantPriceConfigTable();
    }
}
