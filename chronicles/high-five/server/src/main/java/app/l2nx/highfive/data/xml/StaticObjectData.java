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

import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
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
 * @author UnAfraid
 */
@Slf4j
public class StaticObjectData implements IXmlReader {
    private Map<Integer, StaticObject> staticObjects = Map.of();
    private Map<Integer, StaticObject> loadingStaticObjects;

    protected StaticObjectData() {
        load();
    }

    @Override
    public void load() {
        loadingStaticObjects = new HashMap<>();
        parseDatapackFile("data/StaticObjects.xml");
        staticObjects = Collections.unmodifiableMap(loadingStaticObjects);
        loadingStaticObjects = null;
        log.info("Loaded {} static object templates.", staticObjects.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("object".equalsIgnoreCase(d.getNodeName())) {
                        final NamedNodeMap attrs = d.getAttributes();
                        final StatSet set = new StatSet();
                        for (int i = 0; i < attrs.getLength(); i++) {
                            final Node att = attrs.item(i);
                            set.set(att.getNodeName(), att.getNodeValue());
                        }

                        addObject(set);
                    }
                }
            }
        }
    }

    /**
     * Initialize an static object based on the stats set and add it to the map.
     * @param set the stats set to add.
     */
    private void addObject(StatSet set) {
        final StaticObject obj = new StaticObject(new CreatureTemplate(new StatSet()), set.getInt("id"));
        obj.setType(set.getInt("type", 0));
        obj.setName(set.getString("name"));
        obj.setMap(set.getString("texture", "none"), set.getInt("map_x", 0), set.getInt("map_y", 0));
        obj.spawnMe(set.getInt("x"), set.getInt("y"), set.getInt("z"));
        loadingStaticObjects.put(obj.getObjectId(), obj);
    }

    /**
     * Retrieves the collection of all initialized static objects.
     * @return a {@link Collection} of {@link StaticObject} instances representing the current static objects in the map.
     */
    public Collection<StaticObject> getStaticObjects() {
        return staticObjects.values();
    }

    public static StaticObjectData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final StaticObjectData INSTANCE = new StaticObjectData();
    }
}
