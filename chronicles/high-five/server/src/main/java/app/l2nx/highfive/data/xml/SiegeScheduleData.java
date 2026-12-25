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

import app.l2nx.highfive.mechanics.siege.SiegeScheduleDate;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * @author UnAfraid
 */
@Slf4j
public class SiegeScheduleData implements IXmlReader {

    private Map<Integer, SiegeScheduleDate> scheduleData = Map.of();
    private Map<Integer, SiegeScheduleDate> loadingScheduleData;

    protected SiegeScheduleData() {
        load();
    }

    @Override
    public void load() {
        loadingScheduleData = new HashMap<>();
        parseDatapackFile("config/SiegeSchedule.xml");
        scheduleData = Map.copyOf(loadingScheduleData);
        loadingScheduleData = null;
        log.info("Loaded {} siege schedulers.", scheduleData.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node cd = n.getFirstChild(); cd != null; cd = cd.getNextSibling()) {
                    switch (cd.getNodeName()) {
                        case "schedule": {
                            final StatSet set = new StatSet();
                            final NamedNodeMap attrs = cd.getAttributes();
                            for (int i = 0; i < attrs.getLength(); i++) {
                                final Node node = attrs.item(i);
                                final String key = node.getNodeName();
                                String val = node.getNodeValue();
                                if ("day".equals(key) && !StringUtils.isNumeric(val)) {
                                    val = Integer.toString(calendarDay(val));
                                }

                                set.set(key, val);
                            }

                            putOnce(loadingScheduleData, set.getInt("castleId"), new SiegeScheduleDate(set));
                            break;
                        }
                    }
                }
            }
        }
    }

    /** @param name as {@link Calendar} has it, such as {@code SUNDAY} */
    private static int calendarDay(String name) {
        return switch (name) {
            case "SUNDAY" -> Calendar.SUNDAY;
            case "MONDAY" -> Calendar.MONDAY;
            case "TUESDAY" -> Calendar.TUESDAY;
            case "WEDNESDAY" -> Calendar.WEDNESDAY;
            case "THURSDAY" -> Calendar.THURSDAY;
            case "FRIDAY" -> Calendar.FRIDAY;
            case "SATURDAY" -> Calendar.SATURDAY;
            default -> throw new IllegalArgumentException("there is no day " + name);
        };
    }

    /**
     * Retrieves the scheduled siege date associated with a specific castle ID.
     * @param castleId the ID of the castle for which to retrieve the siege schedule date
     * @return the {@code SiegeScheduleDate} for the specified castle ID, or {@code null} if no schedule data is available for this castle ID
     */
    public SiegeScheduleDate getScheduleDateForCastleId(int castleId) {
        return scheduleData.get(castleId);
    }

    public static SiegeScheduleData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final SiegeScheduleData INSTANCE = new SiegeScheduleData();
    }
}
