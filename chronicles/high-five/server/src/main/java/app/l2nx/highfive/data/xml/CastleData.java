/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.data.holders.CastleTemplate;
import app.l2nx.highfive.data.holders.SiegeGuardSpawn;
import app.l2nx.highfive.data.holders.TowerPlace;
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
public class CastleData implements IXmlReader {

    private Map<Integer, CastleTemplate> castles = Map.of();
    private Map<Integer, CastleTemplate> loadingCastles;

    protected CastleData() {
        load();
    }

    @Override
    public void load() {
        loadingCastles = new TreeMap<>();
        parseDatapackFile("data/Castles.xml");
        castles = Collections.unmodifiableMap(loadingCastles);
        loadingCastles = null;
        log.info("Loaded {} castles.", castles.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                listNode -> forEach(listNode, "castle", castleNode -> {
                    final List<SiegeGuardSpawn> siegeGuards = new ArrayList<>();
                    forEach(
                            castleNode,
                            "siegeGuard",
                            guardNode -> siegeGuards.add(SiegeGuardSpawn.of(new StatSet(parseAttributes(guardNode)))));
                    final List<TowerPlace> controlTowers = new ArrayList<>();
                    forEach(
                            castleNode,
                            "controlTower",
                            towerNode -> controlTowers.add(TowerPlace.of(new StatSet(parseAttributes(towerNode)))));
                    final Map<Integer, TowerPlace> flameTowers = new TreeMap<>();
                    forEach(castleNode, "flameTower", towerNode -> {
                        final StatSet tower = new StatSet(parseAttributes(towerNode));
                        putOnce(flameTowers, tower.getInt("number"), TowerPlace.of(tower));
                    });
                    final StatSet set = new StatSet(parseAttributes(castleNode));
                    final CastleTemplate castle = CastleTemplate.builder()
                            .id(set.getInt("id"))
                            .name(set.getString("name"))
                            .maxMercenaries(set.getInt("maxMercenaries"))
                            .controlTowers(controlTowers)
                            .flameTowers(flameTowers.values())
                            .siegeGuards(siegeGuards)
                            .build();
                    putOnce(loadingCastles, castle.id(), castle);
                }));
    }

    public Collection<CastleTemplate> getCastles() {
        return castles.values();
    }

    public CastleTemplate getCastle(int castleId) {
        return castles.get(castleId);
    }

    public static CastleData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final CastleData INSTANCE = new CastleData();
    }
}
