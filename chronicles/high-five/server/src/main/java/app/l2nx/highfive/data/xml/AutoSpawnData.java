/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.data.holders.AutoSpawnGroup;
import app.l2nx.highfive.data.holders.SpawnPoint;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;

@Slf4j
public class AutoSpawnData implements IXmlReader {

    private List<AutoSpawnGroup> groups = List.of();
    private List<AutoSpawnGroup> loadingGroups;

    protected AutoSpawnData() {
        load();
    }

    @Override
    public void load() {
        loadingGroups = new ArrayList<>();
        parseDatapackFile("data/AutoSpawns.xml");
        groups = List.copyOf(loadingGroups);
        loadingGroups = null;
        log.info("Loaded {} auto spawn groups.", groups.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                listNode -> forEach(listNode, "group", groupNode -> {
                    final List<SpawnPoint> locations = new ArrayList<>();
                    forEach(
                            groupNode,
                            "location",
                            locationNode -> locations.add(SpawnPoint.of(new StatSet(parseAttributes(locationNode)))));
                    final AutoSpawnGroup group = AutoSpawnGroup.of(new StatSet(parseAttributes(groupNode)), locations);
                    // A despawning group respawns at a fixed rate, and the world loop rejects a period of zero.
                    if ((group.despawnDelaySeconds() > 0) && (group.respawnDelaySeconds() == 0)) {
                        log.warn(
                                "Skipping auto spawn group of NPC {}: respawnDelaySeconds is 0 while it despawns.",
                                group.npcId());
                        return;
                    }

                    loadingGroups.add(group);
                }));
    }

    public List<AutoSpawnGroup> getGroups() {
        return groups;
    }

    public static AutoSpawnData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AutoSpawnData INSTANCE = new AutoSpawnData();
    }
}
