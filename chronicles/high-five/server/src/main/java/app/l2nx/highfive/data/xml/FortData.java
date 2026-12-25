/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.data.holders.CommanderPlace;
import app.l2nx.highfive.data.holders.FlagPlace;
import app.l2nx.highfive.data.holders.FortSpawn;
import app.l2nx.highfive.data.holders.FortTemplate;
import app.l2nx.highfive.data.holders.SiegeGuardSpawn;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;

@Slf4j
public class FortData implements IXmlReader {

    private Map<Integer, FortTemplate> forts = Map.of();
    private Map<Integer, FortTemplate> loadingForts;

    protected FortData() {
        load();
    }

    @Override
    public void load() {
        loadingForts = new TreeMap<>();
        parseDatapackFile("data/Forts.xml");
        forts = Collections.unmodifiableMap(loadingForts);
        loadingForts = null;
        log.info("Loaded {} forts.", forts.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                listNode -> forEach(listNode, "fort", fortNode -> {
                    final List<SiegeGuardSpawn> siegeGuards = new ArrayList<>();
                    forEach(
                            fortNode,
                            "siegeGuard",
                            guardNode -> siegeGuards.add(SiegeGuardSpawn.of(new StatSet(parseAttributes(guardNode)))));
                    final List<FortSpawn> spawns = new ArrayList<>();
                    forEach(
                            fortNode,
                            "spawn",
                            spawnNode -> spawns.add(FortSpawn.of(new StatSet(parseAttributes(spawnNode)))));
                    final List<CommanderPlace> commanders = new ArrayList<>();
                    forEach(
                            fortNode,
                            "commander",
                            placeNode -> commanders.add(CommanderPlace.of(new StatSet(parseAttributes(placeNode)))));
                    final List<FlagPlace> flags = new ArrayList<>();
                    forEach(
                            fortNode,
                            "flag",
                            placeNode -> flags.add(FlagPlace.of(new StatSet(parseAttributes(placeNode)))));
                    final StatSet set = new StatSet(parseAttributes(fortNode));
                    final FortTemplate fort = FortTemplate.builder()
                            .id(set.getInt("id"))
                            .name(set.getString("name"))
                            .type(set.getInt("type"))
                            .commanders(commanders)
                            .flags(flags)
                            .siegeGuards(siegeGuards)
                            .spawns(spawns)
                            .build();
                    putOnce(loadingForts, fort.id(), fort);
                }));
    }

    public Collection<FortTemplate> getForts() {
        return forts.values();
    }

    public FortTemplate getFort(int fortId) {
        return forts.get(fortId);
    }

    public static FortData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final FortData INSTANCE = new FortData();
    }
}
