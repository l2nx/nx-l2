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

import app.l2nx.highfive.config.DevelopmentConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.data.SpawnGroupTable;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.spawns.SpawnGroup;
import app.l2nx.highfive.entity.spawns.SpawnGroupEntry;
import app.l2nx.highfive.entity.spawns.SpawnSelection;
import app.l2nx.highfive.entity.zone.ZoneForm;
import app.l2nx.highfive.entity.zone.form.ZoneCuboid;
import app.l2nx.highfive.entity.zone.form.ZoneCylinder;
import app.l2nx.highfive.entity.zone.form.ZoneNPoly;
import app.l2nx.highfive.entity.zone.type.NpcSpawnTerritory;
import app.l2nx.highfive.managers.DayNightSpawnManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.taskmanagers.SpawnGroupTaskManager;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * @author Mobius
 */
@Slf4j
public class SpawnData implements IXmlReader {

    private Map<Integer, String> spawnTemplates = Map.of(0, "None");
    private Map<Integer, String> loadingSpawnTemplates;
    private Set<String> parsedFiles;
    private int spawnCount = 0;

    protected SpawnData() {
        load();
    }

    @Override
    public void load() {
        if (!DevelopmentConfig.NO_SPAWNS) {
            // Reloading must not accumulate: groups respawn from scratch and pending replacements die with them.
            spawnCount = 0;
            parsedFiles = new HashSet<>();
            loadingSpawnTemplates = new HashMap<>(spawnTemplates);
            NpcPersonalAIData.getInstance().startLoading();
            SpawnTable.getInstance().removeGroupSpawns();

            SpawnGroupTable.getInstance().clear();
            SpawnGroupTaskManager.getInstance().clear();
            ZoneManager.getInstance().clearBannedTerritories();

            log.info("Initializing spawns...");
            parseDatapackDirectory("data/spawns", true);
            checkMissingFiles(new File(".", "data/spawns"));
            spawnTemplates = Collections.unmodifiableMap(loadingSpawnTemplates);
            loadingSpawnTemplates = null;
            NpcPersonalAIData.getInstance().publish();
            for (SpawnGroup group : SpawnGroupTable.getInstance().getGroups()) {
                spawnCount += group.initialSpawn();
            }

            if (!SpawnGroupTable.getInstance().getGroups().isEmpty()) {
                log.info(
                        "{} spawn groups initialized.",
                        SpawnGroupTable.getInstance().getGroups().size());
            }

            log.info("{} spawn files parsed.", parsedFiles.size());
            parsedFiles = null;
            log.info("{} spawns have been initialized!", spawnCount);
        }
    }

    /**
     * Reports datapack files that were silently omitted by XML validation errors.
     * @param directory the directory to verify recursively
     */
    private void checkMissingFiles(File directory) {
        final File[] files = directory.listFiles();
        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file.isDirectory()) {
                checkMissingFiles(file);
            } else if (file.getName().toLowerCase().endsWith(".xml") && !parsedFiles.contains(file.getAbsolutePath())) {
                log.error("{} was not parsed!", file.getPath());
            }
        }
    }

    /**
     * Verifies if the template exists and it's spawnable.
     * @param npcId the NPC ID
     * @return {@code true} if the NPC ID belongs to an spawnable tempalte, {@code false} otherwise
     */
    private boolean checkTemplate(int npcId) {
        final NpcTemplate npcTemplate = NpcData.getInstance().getTemplate(npcId);
        if (npcTemplate == null) {
            // Log a warning for invalid NPC IDs outside the fake player range [80000, 89999].
            // This hardcoded check provides a resource-constrained solution to prevent unnecessary logging.
            if (FakePlayersConfig.FAKE_PLAYERS_ENABLED || ((npcId < 80000) && (npcId > 89999))) {
                log.warn("Requested spawn for non-existing NPC: {}.", npcId);
            }

            return false;
        }

        if (npcTemplate.isType("SiegeGuard") || npcTemplate.isType("RaidBoss")) {
            // Do not spawn.
            return false;
        }

        if (!FakePlayersConfig.FAKE_PLAYERS_ENABLED && npcTemplate.isFakePlayer()) {
            return false;
        }

        return true;
    }

    @Override
    public void parseDocument(Document document, File file) {
        parsedFiles.add(file.getAbsolutePath());

        NamedNodeMap attrs;
        for (Node list = document.getFirstChild(); list != null; list = list.getNextSibling()) {
            if (list.getNodeName().equalsIgnoreCase("list")) {
                attrs = list.getAttributes();

                // Skip disabled spawnlists.
                if (!Boolean.parseBoolean(attrs.getNamedItem("enabled").getNodeValue())) {
                    continue;
                }

                for (Node param = list.getFirstChild(); param != null; param = param.getNextSibling()) {
                    attrs = param.getAttributes();
                    if (param.getNodeName().equalsIgnoreCase("spawn")) {
                        String territoryName = null;
                        String spawnName = null;
                        Map<String, Integer> map = null;

                        // Check, if spawn name specified.
                        if (attrs.getNamedItem("name") != null) {
                            spawnName = parseString(attrs, "name");
                        }

                        // Check, if spawn territory specified.
                        if (attrs.getNamedItem("zone") != null) {
                            territoryName = parseString(attrs, "zone");
                        }

                        // Check, if a territory list is specified. Only spawn groups use it, one slot per territory.
                        String[] territoryNames = null;
                        if (attrs.getNamedItem("zones") != null) {
                            if (territoryName != null) {
                                log.warn("Zone and zones are exclusive, ignoring zones in {}", file.getName());
                            } else {
                                territoryNames = parseString(attrs, "zones").split(";");
                                territoryName = territoryNames[0];
                            }
                        }

                        // Check, if entry selection specified. Blocks without it keep the default spawning path.
                        SpawnGroup group = null;
                        if (attrs.getNamedItem("selection") != null) {
                            final String selectionValue = parseString(attrs, "selection");
                            final SpawnSelection selection;
                            if ("random".equalsIgnoreCase(selectionValue)) {
                                selection = SpawnSelection.RANDOM;
                            } else if ("randomFill".equalsIgnoreCase(selectionValue)) {
                                selection = SpawnSelection.RANDOM_FILL;
                            } else {
                                if (!"all".equalsIgnoreCase(selectionValue)) {
                                    log.warn(
                                            "Unknown selection \"{}\" in {}, using all.",
                                            selectionValue,
                                            file.getName());
                                }

                                selection = SpawnSelection.ALL;
                            }

                            int maximumNpc =
                                    attrs.getNamedItem("maximumNpc") != null ? parseInteger(attrs, "maximumNpc") : 0;
                            if ((selection == SpawnSelection.RANDOM) && (maximumNpc > 0)) {
                                // Retail random_spawn never reads the cap, accepting it silently would suggest
                                // otherwise.
                                log.warn(
                                        "MaximumNpc is not read by random selection, ignoring it in {}",
                                        file.getName());
                                maximumNpc = 0;
                            }

                            if ((selection == SpawnSelection.RANDOM_FILL) && (maximumNpc <= 0)) {
                                log.warn(
                                        "RandomFill requires maximumNpc, the group in {} will spawn nothing.",
                                        file.getName());
                            }

                            final String groupName = spawnName != null
                                    ? spawnName
                                    : (territoryName != null ? territoryName : file.getName());
                            group = new SpawnGroup(groupName, selection, maximumNpc);
                            SpawnGroupTable.getInstance().addGroup(group);
                        } else if (territoryNames != null) {
                            log.warn(
                                    "Zones requires an entry selection, using only the first territory in {}",
                                    file.getName());
                            territoryNames = null;
                        }

                        for (Node npctag = param.getFirstChild(); npctag != null; npctag = npctag.getNextSibling()) {
                            attrs = npctag.getAttributes();

                            // Check if there are any AI parameters.
                            if (npctag.getNodeName().equalsIgnoreCase("AIData")) {
                                attrs = npctag.getAttributes();
                                if (map == null) {
                                    map = new HashMap<>();
                                }

                                for (Node c = npctag.getFirstChild(); c != null; c = c.getNextSibling()) {
                                    // Skip odd nodes.
                                    if (c.getNodeName().equals("#text")) {
                                        continue;
                                    }

                                    int val;
                                    switch (c.getNodeName()) {
                                        case "disableRandomAnimation":
                                        case "disableRandomWalk": {
                                            val = Boolean.parseBoolean(c.getTextContent()) ? 1 : 0;
                                            break;
                                        }
                                        default: {
                                            val = Integer.parseInt(c.getTextContent());
                                        }
                                    }

                                    map.put(c.getNodeName(), val);
                                }
                            }
                            // Check for NPC spawn territories.
                            else if (npctag.getNodeName().equalsIgnoreCase("territory")) {
                                // Territories can declare their own name, defaulting to the block zone.
                                final String declaredName =
                                        attrs.getNamedItem("name") != null ? parseString(attrs, "name") : territoryName;
                                if (ZoneManager.getInstance().spawnTerritoryExists(declaredName)) {
                                    continue;
                                }

                                final int minZ = parseInteger(attrs, "minZ");
                                final int maxZ = parseInteger(attrs, "maxZ");
                                final String zoneShape = parseString(attrs, "shape", "NPoly");

                                final List<int[]> rs = new ArrayList<>();
                                int[][] coords;
                                ZoneForm zoneForm = null;
                                try {
                                    for (Node c = npctag.getFirstChild(); c != null; c = c.getNextSibling()) {
                                        if ("node".equalsIgnoreCase(c.getNodeName())) {
                                            attrs = c.getAttributes();
                                            final int[] point = new int[2];
                                            point[0] = parseInteger(attrs, "x");
                                            point[1] = parseInteger(attrs, "y");
                                            rs.add(point);
                                        }
                                    }

                                    coords = rs.toArray(new int[0][2]);
                                    rs.clear();

                                    if ((coords == null) || (coords.length == 0)) {
                                        log.warn(
                                                "SpawnTable: missing data for spawn territory: {} XML file: {}",
                                                declaredName,
                                                file.getName());
                                        continue;
                                    }

                                    // Create this zone. Parsing for cuboids is a bit different than for other polygons
                                    // cuboids need exactly 2 points to be defined.
                                    // Other polygons need at least 3 (one per vertex).
                                    if (zoneShape.equalsIgnoreCase("Cuboid")) {
                                        if (coords.length == 2) {
                                            zoneForm = new ZoneCuboid(
                                                    coords[0][0], coords[1][0], coords[0][1], coords[1][1], minZ, maxZ);
                                        } else {
                                            log.warn(
                                                    "SpawnTable: Missing cuboid vertex data for territory: {} in file:"
                                                            + " {}",
                                                    declaredName,
                                                    file.getName());
                                            continue;
                                        }
                                    } else if (zoneShape.equalsIgnoreCase("NPoly")) {
                                        // nPoly needs to have at least 3 vertices.
                                        if (coords.length > 2) {
                                            final int[] aX = new int[coords.length];
                                            final int[] aY = new int[coords.length];
                                            for (int i = 0; i < coords.length; i++) {
                                                aX[i] = coords[i][0];
                                                aY[i] = coords[i][1];
                                            }

                                            zoneForm = new ZoneNPoly(aX, aY, minZ, maxZ);
                                        } else {
                                            log.warn(
                                                    "SpawnTable: Bad data for territory: {} in file: {}",
                                                    declaredName,
                                                    file.getName());
                                            continue;
                                        }
                                    } else if (zoneShape.equalsIgnoreCase("Cylinder")) {
                                        // A Cylinder zone requires a center point at x,y and a radius.
                                        final int zoneRad = Integer.parseInt(
                                                attrs.getNamedItem("rad").getNodeValue());
                                        if ((coords.length == 1) && (zoneRad > 0)) {
                                            zoneForm =
                                                    new ZoneCylinder(coords[0][0], coords[0][1], minZ, maxZ, zoneRad);
                                        } else {
                                            log.warn(
                                                    "SpawnTable: Bad data for territory: {} in file: {}",
                                                    declaredName,
                                                    file.getName());
                                            continue;
                                        }
                                    } else {
                                        log.warn(
                                                "SpawnTable: Unknown shape: \"{}\"  for territory: {} in file: {}",
                                                zoneShape,
                                                declaredName,
                                                file.getName());
                                        continue;
                                    }
                                } catch (Exception e) {
                                    log.warn(
                                            "SpawnTable: Failed to load territory {} coordinates: {}",
                                            declaredName,
                                            e.getMessage(),
                                            e);
                                }

                                ZoneManager.getInstance()
                                        .addSpawnTerritory(declaredName, new NpcSpawnTerritory(declaredName, zoneForm));
                            }
                            // Check for NPC banned spawn territories.
                            else if (npctag.getNodeName().equalsIgnoreCase("banned_territory")) {
                                if (!ZoneManager.getInstance().spawnTerritoryExists(territoryName)) {
                                    log.warn(
                                            "SpawnTable: banned_territory {} must be set after normal territory.",
                                            territoryName);
                                    continue;
                                }

                                final int minZ = parseInteger(attrs, "minZ");
                                final int maxZ = parseInteger(attrs, "maxZ");
                                final String zoneShape = parseString(attrs, "shape", "NPoly");

                                final List<int[]> rs = new ArrayList<>();
                                int[][] coords;
                                ZoneForm zoneForm = null;
                                try {
                                    for (Node c = npctag.getFirstChild(); c != null; c = c.getNextSibling()) {
                                        if ("node".equalsIgnoreCase(c.getNodeName())) {
                                            attrs = c.getAttributes();
                                            final int[] point = new int[2];
                                            point[0] = parseInteger(attrs, "x");
                                            point[1] = parseInteger(attrs, "y");
                                            rs.add(point);
                                        }
                                    }

                                    coords = rs.toArray(new int[0][2]);
                                    rs.clear();

                                    if ((coords == null) || (coords.length == 0)) {
                                        log.warn(
                                                "SpawnTable: missing data for spawn banned_territory: {} XML file: {}",
                                                territoryName,
                                                file.getName());
                                        continue;
                                    }

                                    // Create this zone. Parsing for cuboids is a bit different than for other polygons
                                    // cuboids need exactly 2 points to be defined.
                                    // Other polygons need at least 3 (one per vertex).
                                    if (zoneShape.equalsIgnoreCase("Cuboid")) {
                                        if (coords.length == 2) {
                                            zoneForm = new ZoneCuboid(
                                                    coords[0][0], coords[1][0], coords[0][1], coords[1][1], minZ, maxZ);
                                        } else {
                                            log.warn(
                                                    "SpawnTable: Missing cuboid vertex data for banned_territory: {}"
                                                            + " in file: {}",
                                                    territoryName,
                                                    file.getName());
                                            continue;
                                        }
                                    } else if (zoneShape.equalsIgnoreCase("NPoly")) {
                                        // nPoly needs to have at least 3 vertices.
                                        if (coords.length > 2) {
                                            final int[] aX = new int[coords.length];
                                            final int[] aY = new int[coords.length];
                                            for (int i = 0; i < coords.length; i++) {
                                                aX[i] = coords[i][0];
                                                aY[i] = coords[i][1];
                                            }

                                            zoneForm = new ZoneNPoly(aX, aY, minZ, maxZ);
                                        } else {
                                            log.warn(
                                                    "SpawnTable: Bad data for banned_territory: {} in file: {}",
                                                    territoryName,
                                                    file.getName());
                                            continue;
                                        }
                                    } else if (zoneShape.equalsIgnoreCase("Cylinder")) {
                                        // A Cylinder zone requires a center point at x,y and a radius.
                                        final int zoneRad = Integer.parseInt(
                                                attrs.getNamedItem("rad").getNodeValue());
                                        if ((coords.length == 1) && (zoneRad > 0)) {
                                            zoneForm =
                                                    new ZoneCylinder(coords[0][0], coords[0][1], minZ, maxZ, zoneRad);
                                        } else {
                                            log.warn(
                                                    "SpawnTable: Bad data for banned_territory: {} in file: {}",
                                                    territoryName,
                                                    file.getName());
                                            continue;
                                        }
                                    } else {
                                        log.warn(
                                                "SpawnTable: Unknown shape: \"{}\"  for banned_territory: {} in file:"
                                                        + " {}",
                                                zoneShape,
                                                territoryName,
                                                file.getName());
                                        continue;
                                    }
                                } catch (Exception e) {
                                    log.warn(
                                            "SpawnTable: Failed to load banned_territory {} coordinates: {}",
                                            territoryName,
                                            e.getMessage(),
                                            e);
                                }

                                ZoneManager.getInstance()
                                        .getSpawnTerritory(territoryName)
                                        .addBannedTerritory(zoneForm);
                            }
                            // Check for NPC spawns.
                            else if (npctag.getNodeName().equalsIgnoreCase("npc")) {
                                // Mandatory.
                                final int templateId = parseInteger(attrs, "id");

                                // Avoid spawning unwanted spawns.
                                if (!checkTemplate(templateId)) {
                                    continue;
                                }

                                // Coordinates are optional, if territory is specified; mandatory otherwise.
                                int x = 0;
                                int y = 0;
                                int z = 0;

                                try {
                                    x = parseInteger(attrs, "x");
                                    y = parseInteger(attrs, "y");
                                    z = parseInteger(attrs, "z");
                                } catch (NullPointerException npe) {
                                    // x, y, z can be unspecified, if this spawn is territory based, do nothing.
                                }

                                if ((x == 0)
                                        && (y == 0)
                                        && (territoryName == null)) // Both coordinates and zone are unspecified.
                                {
                                    log.warn(
                                            "XML Spawnlist: Spawn could not be initialized, both coordinates and zone"
                                                    + " are unspecified for ID {}",
                                            templateId);
                                    continue;
                                }

                                final Node countNode = attrs.getNamedItem("count");
                                final int count = countNode == null ? 1 : parseInteger(attrs, "count");

                                final StatSet spawnInfo = new StatSet();
                                spawnInfo.set("npcTemplateid", templateId);
                                spawnInfo.set("x", x);
                                spawnInfo.set("y", y);
                                spawnInfo.set("z", z);
                                spawnInfo.set("territoryName", territoryName);
                                spawnInfo.set("spawnName", spawnName);

                                // Trying to read optional parameters.
                                if (attrs.getNamedItem("heading") != null) {
                                    spawnInfo.set("heading", parseInteger(attrs, "heading"));
                                }

                                if (attrs.getNamedItem("respawnDelay") != null) {
                                    spawnInfo.set("respawnDelay", parseInteger(attrs, "respawnDelay"));
                                }

                                if (attrs.getNamedItem("respawnRandom") != null) {
                                    spawnInfo.set("respawnRandom", parseInteger(attrs, "respawnRandom"));
                                }

                                if (attrs.getNamedItem("chaseRange") != null) {
                                    spawnInfo.set("chaseRange", parseInteger(attrs, "chaseRange"));
                                }

                                if (attrs.getNamedItem("periodOfDay") != null) {
                                    final String period =
                                            attrs.getNamedItem("periodOfDay").getNodeValue();
                                    if (period.equalsIgnoreCase("day") || period.equalsIgnoreCase("night")) {
                                        spawnInfo.set("periodOfDay", period.equalsIgnoreCase("day") ? 1 : 2);
                                    }
                                }

                                spawnInfo.set("fileName", file.getPath());

                                // Group entries keep their count as the entry quota, one spawn slot per territory
                                // manages them.
                                if (group != null) {
                                    if (spawnInfo.getInt("periodOfDay", 0) != 0) {
                                        // No retail maker mixes rolling with the day night gate and
                                        // DayNightSpawnManager bypasses decreaseCount.
                                        log.warn(
                                                "PeriodOfDay cannot be combined with an entry selection, skipping NPC"
                                                        + " {} in {}",
                                                templateId,
                                                file.getName());
                                        continue;
                                    }

                                    addGroupSpawn(group, spawnInfo, map, count, territoryNames);
                                    continue;
                                }

                                for (int i = 0; i < count; i++) {
                                    spawnCount += addSpawn(spawnInfo, map);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Creates NPC spawn
     * @param spawnInfo StatSet of spawn parameters
     * @param aiData Map of specific AI parameters for this spawn
     * @return count NPC instances, spawned by this spawn
     */
    private int addSpawn(StatSet spawnInfo, Map<String, Integer> aiData) {
        Spawn spawnDat;
        int ret = 0;
        try {
            spawnDat = createSpawn(spawnInfo, aiData);
            switch (spawnInfo.getInt("periodOfDay", 0)) {
                case 0: // Default
                {
                    ret += spawnDat.init();
                    break;
                }
                case 1: // Day
                {
                    DayNightSpawnManager.getInstance().addDayCreature(spawnDat);
                    ret = 1;
                    break;
                }
                case 2: // Night
                {
                    DayNightSpawnManager.getInstance().addNightCreature(spawnDat);
                    ret = 1;
                    break;
                }
            }

            registerSpawn(spawnDat, spawnInfo.getString("fileName", "None"));
        } catch (Exception e) {
            // Problem with initializing spawn, go to next one.
            log.warn("Spawn could not be initialized: {}", e.getMessage(), e);
        }

        return ret;
    }

    /**
     * Creates a spawn group entry backed by one spawn slot per territory and adds it to the group.<br>
     * Group slots never call {@link Spawn#init()}, the group performs the spawning itself.
     * @param group the spawn group the entry belongs to
     * @param spawnInfo StatSet of spawn parameters
     * @param aiData Map of specific AI parameters for this spawn
     * @param total the unit quota of the entry
     * @param territoryNames the territories of the group, {@code null} when the block declares a single zone
     */
    private void addGroupSpawn(
            SpawnGroup group, StatSet spawnInfo, Map<String, Integer> aiData, int total, String[] territoryNames) {
        try {
            final SpawnGroupEntry entry = new SpawnGroupEntry(
                    total, spawnInfo.getInt("respawnDelay", 0), spawnInfo.getInt("respawnRandom", 0));
            final int slotCount = territoryNames != null ? territoryNames.length : 1;
            for (int i = 0; i < slotCount; i++) {
                if (territoryNames != null) {
                    spawnInfo.set("territoryName", territoryNames[i]);
                }

                final Spawn spawnDat = createSpawn(spawnInfo, aiData);
                spawnDat.setAmount(total);
                if ((group.getSelection() != SpawnSelection.ALL) || (spawnInfo.getInt("respawnDelay", 0) <= 0)) {
                    // Rolling groups replace their own units; ALL slots keep the regular per slot respawn with its
                    // fixed species.
                    spawnDat.stopRespawn();
                }

                final NpcSpawnTerritory slotTerritory = spawnDat.getSpawnTerritory();
                if (slotTerritory != null) {
                    // Location equality would collapse unspawned slots inside the SpawnTable set, seed each slot with
                    // its own territory point.
                    spawnDat.setXYZ(slotTerritory.getRandomPoint());
                }

                spawnDat.setGroup(group);
                entry.addSlot(spawnDat);
            }

            // Register only after every slot was created, a failed slot must not leave half an entry behind.
            for (Spawn slot : entry.getSlots()) {
                registerSpawn(slot, spawnInfo.getString("fileName", "None"));
            }

            group.addEntry(entry);
        } catch (Exception e) {
            // Problem with initializing spawn, go to next one.
            log.warn("Group spawn could not be initialized: {}", e.getMessage(), e);
        }
    }

    /**
     * Builds and configures a {@link Spawn} from the given parameters.
     * @param spawnInfo StatSet of spawn parameters
     * @param aiData Map of specific AI parameters for this spawn
     * @return the configured spawn
     * @throws Exception when the spawn could not be constructed
     */
    private Spawn createSpawn(StatSet spawnInfo, Map<String, Integer> aiData) throws Exception {
        final Spawn spawnDat = new Spawn(spawnInfo.getInt("npcTemplateid"));
        spawnDat.setAmount(spawnInfo.getInt("count", 1));
        spawnDat.setXYZ(spawnInfo.getInt("x", 0), spawnInfo.getInt("y", 0), spawnInfo.getInt("z", 0));
        spawnDat.setHeading(spawnInfo.getInt("heading", -1));
        spawnDat.setRespawnDelay(spawnInfo.getInt("respawnDelay", 0), spawnInfo.getInt("respawnRandom", 0));
        spawnDat.setChaseRange(spawnInfo.getInt("chaseRange", 0));
        spawnDat.setLocationId(spawnInfo.getInt("locId", 0));
        final String territoryName = spawnInfo.getString("territoryName", "");
        final String spawnName = spawnInfo.getString("spawnName", "");
        if (!spawnName.isEmpty()) {
            spawnDat.setName(spawnName);
        }

        if (!territoryName.isEmpty()) {
            spawnDat.setSpawnTerritory(ZoneManager.getInstance().getSpawnTerritory(territoryName));
        }

        // Register AI Data for this spawn.
        NpcPersonalAIData.getInstance().storeData(spawnDat, aiData);
        return spawnDat;
    }

    /**
     * Assigns the spawn template id of the source file and registers the spawn on the {@link SpawnTable}.
     * @param spawnDat the spawn to register
     * @param fileName the datapack file the spawn was declared in
     */
    private void registerSpawn(Spawn spawnDat, String fileName) {
        if (loadingSpawnTemplates.values().contains(fileName)) {
            for (Entry<Integer, String> entry : loadingSpawnTemplates.entrySet()) {
                if (entry.getValue().equals(fileName)) {
                    spawnDat.setSpawnTemplateId(entry.getKey());
                    break;
                }
            }
        } else {
            final int newId = loadingSpawnTemplates.size();
            loadingSpawnTemplates.put(newId, fileName);
            spawnDat.setSpawnTemplateId(newId);
        }

        SpawnTable.getInstance().addSpawn(spawnDat);
    }

    /**
     * Retrieves the file path associated with the specified spawn template ID.
     * @param templateId the unique ID of the spawn template.
     * @return the file path corresponding to the specified template ID, or {@code null} if not found.
     */
    public String getSpawnFile(int templateId) {
        return spawnTemplates.get(templateId);
    }

    public static SpawnData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final SpawnData INSTANCE = new SpawnData();
    }
}
