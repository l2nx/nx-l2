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
package app.l2nx.highfive.managers;

import app.l2nx.highfive.data.holders.StringStringHolder;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * Instance manager.
 * @author evill33t, GodKratos, Mobius
 */
@Slf4j
@Component
public class InstanceManager implements IXmlReader {
    private static volatile InstanceManager instance;

    private static final Map<Integer, Instance> INSTANCES = new ConcurrentHashMap<>();
    private final Map<Integer, InstanceWorld> instanceWorlds = new ConcurrentHashMap<>();
    private int dynamic = 300000;

    private static final Map<Integer, String> instanceIdNames = new HashMap<>();
    private final List<StringStringHolder> instanceTemplateNames = new ArrayList<>();

    private final Map<Integer, String> instanceTemplates = new ConcurrentHashMap<>();

    public InstanceManager() {
        instance = this;
    }

    @Override
    public void load() {
        // A reload keeps the running universes and their objects.
        if (!INSTANCES.containsKey(0)) {
            INSTANCES.put(-1, new Instance(-1));
            log.info("Multiverse Instance created.");

            INSTANCES.put(0, new Instance(0));
            log.info("Universe Instance created.");
        }

        instanceIdNames.clear();
        parseDatapackFile("data/InstanceNames.xml");
        log.info("Loaded {} instance names.", instanceIdNames.size());

        instanceTemplates.clear();
        parseDatapackDirectory("data/instances", true);
        log.info("Loaded {} instance templates.", instanceTemplates.size());
    }

    /** @return the wall-clock reenter time in epoch milliseconds, {@code -1} when the instance has none */
    public long getInstanceTime(Player player, int id) {
        return player.getInstanceTimes().getOrDefault(id, -1L);
    }

    /** @return the wall-clock reenter times in epoch milliseconds by instance template */
    public Map<Integer, Long> getAllInstanceTimes(Player player) {
        return player.getInstanceTimes();
    }

    public void setInstanceTime(Player player, int id, long time) {
        player.getInstanceTimes().put(id, time);
    }

    public void deleteInstanceTime(Player player, int id) {
        player.getInstanceTimes().remove(id);
    }

    public String getInstanceIdName(int id) {
        return instanceIdNames.getOrDefault(id, "UnknownInstance");
    }

    public Collection<StringStringHolder> getInstanceTemplateNames() {
        return instanceTemplateNames;
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            switch (n.getNodeName()) {
                case "list": {
                    NamedNodeMap attrs;
                    for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                        if ("instance".equals(d.getNodeName())) {
                            attrs = d.getAttributes();
                            final int id = parseInteger(attrs, "id");
                            final String name = attrs.getNamedItem("name").getNodeValue();
                            instanceIdNames.put(id, name);
                            instanceTemplateNames.add(StringStringHolder.builder()
                                    .string1(String.valueOf(id))
                                    .string2(name)
                                    .build());
                        }
                    }
                    break;
                }
                case "instance": {
                    final NamedNodeMap attrs = n.getAttributes();
                    instanceTemplates.put(
                            parseInteger(attrs, "id"),
                            file.getPath()
                                    .substring(file.getPath().lastIndexOf(File.separator + "instances" + File.separator)
                                            + 11));
                    break;
                }
            }
        }
    }

    public void addWorld(InstanceWorld world) {
        instanceWorlds.put(world.getInstanceId(), world);
    }

    public InstanceWorld getWorld(int instanceId) {
        return instanceWorlds.get(instanceId);
    }

    public InstanceWorld getWorld(WorldObject object) {
        return instanceWorlds.get(object.getInstanceId());
    }

    public InstanceWorld getPlayerWorld(Player player) {
        for (InstanceWorld temp : instanceWorlds.values()) {
            if ((temp != null) && (temp.isAllowed(player))) {
                return temp;
            }
        }

        return null;
    }

    public void destroyInstance(int instanceid) {
        if (instanceid <= 0) {
            return;
        }

        final Instance temp = INSTANCES.get(instanceid);
        if (temp != null) {
            temp.removeNpcs();
            temp.removePlayers();
            temp.removeDoors();
            temp.cancelTimer();
            INSTANCES.remove(instanceid);
            instanceWorlds.remove(instanceid);
        }
    }

    public Instance getInstance(int instanceid) {
        return INSTANCES.get(instanceid);
    }

    public Map<Integer, Instance> getInstances() {
        return INSTANCES;
    }

    public int getPlayer(int objectId) {
        for (Instance temp : INSTANCES.values()) {
            if (temp == null) {
                continue;
            }

            if (temp.containsPlayer(objectId)) {
                return temp.getId();
            }
        }

        // Instance 0 is the open world.
        return 0;
    }

    public boolean createInstanceFromTemplate(int id, int templateId) {
        if (getInstance(id) != null) {
            return false;
        }

        final Instance instance = new Instance(id);
        INSTANCES.put(id, instance);
        instance.loadInstanceTemplate(templateId);
        instance.spawnDoors();
        instance.spawnGroup("general");
        return true;
    }

    /** @param templateId {@code 0} or less creates an empty instance */
    public synchronized Instance createDynamicInstance(int templateId) {
        while (getInstance(dynamic) != null) {
            dynamic++;
            if (dynamic == Integer.MAX_VALUE) {
                log.warn("More then {} instances created", (Integer.MAX_VALUE - 300000));
                dynamic = 300000;
            }
        }

        final Instance instance = new Instance(dynamic);
        INSTANCES.put(dynamic, instance);
        if (templateId > 0) {
            instance.loadInstanceTemplate(templateId);
            instance.spawnDoors();
            instance.spawnGroup("general");
        }

        return instance;
    }

    /** @return the template file path, {@code null} when the template is unknown */
    public String getInstanceTemplateFileName(int id) {
        return instanceTemplates.get(id);
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static InstanceManager getInstance() {
        final InstanceManager current = instance;
        if (current == null) {
            throw new IllegalStateException("InstanceManager is used before the Spring context created it.");
        }
        return current;
    }
}
