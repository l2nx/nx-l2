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

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.data.SpawnGroupTable;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.spawns.SpawnGroup;
import app.l2nx.highfive.entity.spawns.SpawnGroupEntry;
import app.l2nx.highfive.entity.spawns.SpawnSelection;
import app.l2nx.highfive.entity.zone.ZoneForm;
import app.l2nx.highfive.entity.zone.form.ZoneForms;
import app.l2nx.highfive.entity.zone.type.NpcSpawnTerritory;
import app.l2nx.highfive.managers.DayNightSpawnManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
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
    private int fileCount;
    private int spawnCount = 0;

    protected SpawnData() {
        load();
    }

    @Override
    public void load() {
        if (!GameSettings.DEVELOPMENT.get().withoutSpawns()) {
            loadingSpawnTemplates = new HashMap<>(spawnTemplates);
            NpcPersonalAIData.getInstance().startLoading();

            log.info("Initializing spawns...");
            parseDatapackDirectory("data/spawns", true);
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

            log.info("{} spawn files parsed.", fileCount);
            log.info("{} spawns have been initialized!", spawnCount);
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
            // 80000 to 89999 are the fake players, whose templates are not loaded while they are off.
            if (FakePlayersConfig.FAKE_PLAYERS_ENABLED || (npcId < 80_000) || (npcId > 89_999)) {
                throw new IllegalArgumentException("there is no NPC " + npcId);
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

    private static ZoneForm formOf(Node territory, String name) {
        try {
            return ZoneForms.read(territory);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("the territory " + name + ": " + e.getMessage(), e);
        }
    }

    @Override
    public void parseDocument(Document document, File file) {
        fileCount++;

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
                                throw new IllegalArgumentException("a spawn has zone or zones, not both");
                            } else {
                                territoryNames = parseString(attrs, "zones").split(";");
                                territoryName = territoryNames[0];
                            }
                        }

                        // Check, if entry selection specified. Blocks without it keep the default spawning path.
                        SpawnGroup group = null;
                        if (attrs.getNamedItem("selection") != null) {
                            final String selectionValue = parseString(attrs, "selection");
                            final SpawnSelection selection = switch (selectionValue) {
                                case "all" -> SpawnSelection.ALL;
                                case "random" -> SpawnSelection.RANDOM;
                                case "randomFill" -> SpawnSelection.RANDOM_FILL;
                                default ->
                                    throw new IllegalArgumentException("there is no selection " + selectionValue);
                            };

                            final int maximumNpc =
                                    attrs.getNamedItem("maximumNpc") != null ? parseInteger(attrs, "maximumNpc") : 0;
                            if ((selection == SpawnSelection.RANDOM) && (maximumNpc > 0)) {
                                // Retail random_spawn never reads the cap, accepting it silently would suggest
                                // otherwise.
                                throw new IllegalArgumentException("the selection random does not read maximumNpc");
                            }

                            if ((selection == SpawnSelection.RANDOM_FILL) && (maximumNpc <= 0)) {
                                throw new IllegalArgumentException("the selection randomFill needs maximumNpc");
                            }

                            final String groupName = spawnName != null
                                    ? spawnName
                                    : (territoryName != null ? territoryName : file.getName());
                            group = new SpawnGroup(groupName, selection, maximumNpc);
                            SpawnGroupTable.getInstance().addGroup(group);
                        } else if (territoryNames != null) {
                            throw new IllegalArgumentException("zones needs a selection");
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

                                final ZoneForm zoneForm = formOf(npctag, declaredName);
                                ZoneManager.getInstance()
                                        .addSpawnTerritory(declaredName, new NpcSpawnTerritory(declaredName, zoneForm));
                            }
                            // Check for NPC banned spawn territories.
                            else if (npctag.getNodeName().equalsIgnoreCase("banned_territory")) {
                                if (!ZoneManager.getInstance().spawnTerritoryExists(territoryName)) {
                                    throw new IllegalArgumentException(
                                            "banned_territory comes after the territory " + territoryName);
                                }

                                final ZoneForm zoneForm = formOf(npctag, territoryName);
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
                                final int x = parseInteger(attrs, "x", 0);
                                final int y = parseInteger(attrs, "y", 0);
                                final int z = parseInteger(attrs, "z", 0);

                                if ((x == 0)
                                        && (y == 0)
                                        && (territoryName == null)) // Both coordinates and zone are unspecified.
                                {
                                    throw new IllegalArgumentException(
                                            "the NPC " + templateId + " has neither a place nor a zone");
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
                                        throw new IllegalArgumentException(
                                                "the NPC " + templateId + " has periodOfDay within a selection");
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
        final SpawnGroupEntry entry =
                new SpawnGroupEntry(total, spawnInfo.getInt("respawnDelay", 0), spawnInfo.getInt("respawnRandom", 0));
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
    }

    /**
     * Builds and configures a {@link Spawn} from the given parameters.
     * @param spawnInfo StatSet of spawn parameters
     * @param aiData Map of specific AI parameters for this spawn
     * @return the configured spawn
     * @throws IllegalArgumentException when the spawn cannot be made
     */
    private Spawn createSpawn(StatSet spawnInfo, Map<String, Integer> aiData) {
        final Spawn spawnDat = spawnOf(spawnInfo.getInt("npcTemplateid"));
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
            final NpcSpawnTerritory territory = ZoneManager.getInstance().getSpawnTerritory(territoryName);
            if (territory == null) {
                throw new IllegalArgumentException("there is no territory " + territoryName);
            }
            spawnDat.setSpawnTerritory(territory);
        }

        // Register AI Data for this spawn.
        NpcPersonalAIData.getInstance().storeData(spawnDat, aiData);
        return spawnDat;
    }

    private static Spawn spawnOf(int npcId) {
        try {
            return new Spawn(npcId);
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("the NPC " + npcId + " cannot be made", e);
        }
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
