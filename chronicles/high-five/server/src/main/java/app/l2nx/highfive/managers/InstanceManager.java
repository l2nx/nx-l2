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

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.holders.StringStringHolder;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.File;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * @author evill33t, GodKratos, Mobius
 */
@Slf4j
@Component
@SingleWriter
public class InstanceManager implements IXmlReader {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static InstanceManager instance;

    private final Int2ObjectLinkedOpenHashMap<Instance> instances = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<InstanceWorld> instanceWorlds = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectOpenHashMap<Life> lives = new Int2ObjectOpenHashMap<>();
    private int dynamic = 300000;

    // Static data: the load fills the loading maps and publishes read-only copies.
    private Int2ObjectMap<String> instanceIdNames = Int2ObjectMaps.emptyMap();
    private List<StringStringHolder> instanceTemplateNames = List.of();
    private Int2ObjectMap<String> instanceTemplates = Int2ObjectMaps.emptyMap();
    private Int2ObjectLinkedOpenHashMap<String> loadingIdNames;
    private Int2ObjectOpenHashMap<String> loadingTemplates;

    public InstanceManager() {
        instance = this;
    }

    @Override
    public void load() {
        WorldPartition.assertOwner();
        instances.put(-1, new Instance(-1));
        log.info("Multiverse Instance created.");

        instances.put(0, new Instance(0));
        log.info("Universe Instance created.");

        loadingIdNames = new Int2ObjectLinkedOpenHashMap<>();
        loadingTemplates = new Int2ObjectOpenHashMap<>();
        parseDatapackFile("data/InstanceNames.xml");
        parseDatapackDirectory("data/instances", true);
        instanceIdNames = Int2ObjectMaps.unmodifiable(loadingIdNames);
        instanceTemplateNames = loadingIdNames.int2ObjectEntrySet().stream()
                .map(entry -> StringStringHolder.builder()
                        .string1(String.valueOf(entry.getIntKey()))
                        .string2(entry.getValue())
                        .build())
                .toList();
        instanceTemplates = Int2ObjectMaps.unmodifiable(loadingTemplates);
        loadingIdNames = null;
        loadingTemplates = null;

        log.info("Loaded {} instance names.", instanceIdNames.size());
        log.info("Loaded {} instance templates.", instanceTemplates.size());
    }

    /** @return the wall-clock reenter time in epoch milliseconds, {@code -1} when the instance has none */
    public long getInstanceTime(Player player, int id) {
        WorldPartition.assertOwner();
        return Reentries.lockedUntil(player, id);
    }

    /** @return a read-only copy of the wall-clock reenter times in epoch milliseconds by instance template */
    public Map<Integer, Long> getAllInstanceTimes(Player player) {
        WorldPartition.assertOwner();
        return Reentries.locksOf(player);
    }

    public void setInstanceTime(Player player, int id, long time) {
        WorldPartition.assertOwner();
        Reentries.lock(player, id, time);
    }

    public void deleteInstanceTime(Player player, int id) {
        WorldPartition.assertOwner();
        Reentries.unlock(player, id);
    }

    public String getInstanceIdName(int id) {
        WorldPartition.assertOwner();
        return instanceIdNames.getOrDefault(id, "UnknownInstance");
    }

    public List<StringStringHolder> getInstanceTemplateNames() {
        WorldPartition.assertOwner();
        return instanceTemplateNames;
    }

    @Override
    public void parseDocument(Document document, File file) {
        WorldPartition.assertOwner();
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            switch (n.getNodeName()) {
                case "list": {
                    NamedNodeMap attrs;
                    for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                        if ("instance".equals(d.getNodeName())) {
                            attrs = d.getAttributes();
                            loadingIdNames.put(
                                    parseInteger(attrs, "id"),
                                    attrs.getNamedItem("name").getNodeValue());
                        }
                    }
                    break;
                }
                case "instance": {
                    final NamedNodeMap attrs = n.getAttributes();
                    loadingTemplates.put(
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
        WorldPartition.assertOwner();
        instanceWorlds.put(world.getInstanceId(), world);
    }

    public InstanceWorld getWorld(int instanceId) {
        WorldPartition.assertOwner();
        return instanceWorlds.get(instanceId);
    }

    public InstanceWorld getWorld(WorldObject object) {
        WorldPartition.assertOwner();
        return instanceWorlds.get(object.getInstanceId());
    }

    public InstanceWorld getPlayerWorld(Player player) {
        WorldPartition.assertOwner();
        for (InstanceWorld temp : instanceWorlds.values()) {
            if (temp.isAllowed(player)) {
                return temp;
            }
        }

        return null;
    }

    public void destroyInstance(int instanceid) {
        WorldPartition.assertOwner();
        if (instanceid <= 0) {
            return;
        }

        final Instance temp = instances.get(instanceid);
        if (temp != null) {
            temp.removeNpcs();
            temp.removePlayers();
            instanceWorlds.remove(instanceid);
            final Life life = lives.remove(instanceid);
            if (life != null) {
                Lives.end(life);
            }
            // The last one has to leave it before it is gone.
            MassWork.run(Kind.CROWD, () -> {
                temp.removeDoors();
                // Whoever leaves last sets it again.
                temp.cancelTimer();
                instances.remove(instanceid, temp);
            });
        }
    }

    /** Lasts until the instance is destroyed; only for an instance that exists. */
    public Life lifeOf(int instanceId) {
        WorldPartition.assertOwner();
        return lives.computeIfAbsent(instanceId, _ -> Lives.begin());
    }

    public static boolean isPvP(int instanceId) {
        WorldPartition.assertOwner();
        final Instance found = getInstance().getInstance(instanceId);
        return found != null && found.isPvP();
    }

    public Instance getInstance(int instanceid) {
        WorldPartition.assertOwner();
        return instances.get(instanceid);
    }

    public Map<Integer, Instance> getInstances() {
        WorldPartition.assertOwner();
        return Int2ObjectMaps.unmodifiable(new Int2ObjectLinkedOpenHashMap<>(instances));
    }

    public int getPlayer(int objectId) {
        WorldPartition.assertOwner();
        for (Instance temp : instances.values()) {
            if (temp.containsPlayer(objectId)) {
                return temp.getId();
            }
        }

        // Instance 0 is the open world.
        return 0;
    }

    public boolean createInstanceFromTemplate(int id, int templateId) {
        WorldPartition.assertOwner();
        if (instances.containsKey(id)) {
            return false;
        }

        final Instance instance = new Instance(id);
        instances.put(id, instance);
        instance.loadInstanceTemplate(templateId);
        instance.spawnDoors();
        instance.spawnGroup("general");
        return true;
    }

    /** @param templateId {@code 0} or less creates an empty instance */
    public Instance createDynamicInstance(int templateId) {
        WorldPartition.assertOwner();
        while (instances.containsKey(dynamic)) {
            dynamic++;
            if (dynamic == Integer.MAX_VALUE) {
                log.warn("More then {} instances created", (Integer.MAX_VALUE - 300000));
                dynamic = 300000;
            }
        }

        final Instance instance = new Instance(dynamic);
        instances.put(dynamic, instance);
        if (templateId > 0) {
            instance.loadInstanceTemplate(templateId);
            instance.spawnDoors();
            instance.spawnGroup("general");
        }

        return instance;
    }

    /** @return the template file path, {@code null} when the template is unknown */
    public String getInstanceTemplateFileName(int id) {
        WorldPartition.assertOwner();
        return instanceTemplates.get(id);
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static InstanceManager getInstance() {
        WorldPartition.assertOwner();
        final InstanceManager current = instance;
        if (current == null) {
            throw new IllegalStateException("InstanceManager is used before the Spring context created it.");
        }
        return current;
    }
}
