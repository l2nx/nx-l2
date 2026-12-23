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

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.SocialClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn.SubClassData;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerclass.Subclass;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * This class loads and manage the characters and pledges skills trees.<br>
 * Here can be found the following skill trees:<br>
 * <ul>
 * <li>Class skill trees: player skill trees for each class.</li>
 * <li>Transfer skill trees: player skill trees for each healer class.</li>
 * <li>Collect skill tree: player skill tree for Gracia related skills.</li>
 * <li>Fishing skill tree: player skill tree for fishing related skills.</li>
 * <li>Transform skill tree: player skill tree for transformation related skills.</li>
 * <li>Sub-Class skill tree: player skill tree for sub-class related skills.</li>
 * <li>Noble skill tree: player skill tree for noblesse related skills.</li>
 * <li>Hero skill tree: player skill tree for heroes related skills.</li>
 * <li>GM skill tree: player skill tree for Game Master related skills.</li>
 * <li>Common skill tree: custom skill tree for players, skills in this skill tree will be available for all players.</li>
 * <li>Pledge skill tree: clan skill tree for main clan.</li>
 * <li>Sub-Pledge skill tree: clan skill tree for sub-clans.</li>
 * </ul>
 * For easy customization of player class skill trees, the parent Id of each class is taken from the XML data, this means you can use a different class parent Id than in the normal game play, for example all 3rd class dagger users will have Treasure Hunter skills as 1st and 2nd class skills.<br>
 * For XML schema please refer to skillTrees.xsd in datapack in xsd folder and for parameters documentation refer to documentation.txt in skillTrees folder.<br>
 * @author Zoey76, Mobius
 */
@Slf4j
public class SkillTreeData implements IXmlReader {
    // ClassId, Map of Skill Hash Code, SkillLearn
    private Map<PlayerClass, Map<Integer, SkillLearn>> classSkillTrees = Map.of();
    private Map<PlayerClass, Map<Integer, SkillLearn>> completeClassSkillTree = Map.of();
    private Map<PlayerClass, Map<Integer, SkillLearn>> transferSkillTrees = Map.of();

    // Skill Hash Code, SkillLearn
    @Getter
    private Map<Integer, SkillLearn> collectSkillTree = Map.of();

    @Getter
    private Map<Integer, SkillLearn> fishingSkillTree = Map.of();

    @Getter
    private Map<Integer, SkillLearn> pledgeSkillTree = Map.of();

    @Getter
    private Map<Integer, SkillLearn> subClassSkillTree = Map.of();

    @Getter
    private Map<Integer, SkillLearn> subPledgeSkillTree = Map.of();

    @Getter
    private Map<Integer, SkillLearn> transformSkillTree = Map.of();

    @Getter
    private Map<Integer, SkillLearn> commonSkillTree = Map.of();

    // Other skill trees
    private Map<Integer, SkillLearn> nobleSkillTree = Map.of();
    private Map<Integer, SkillLearn> heroSkillTree = Map.of();
    private Map<Integer, SkillLearn> gameMasterSkillTree = Map.of();
    private Map<Integer, SkillLearn> gameMasterAuraSkillTree = Map.of();

    // Checker, sorted arrays of hash codes
    private Map<Integer, int[]> skillsByClassIdHashCodes; // Occupation skills
    private Map<Integer, int[]> skillsByRaceHashCodes; // Race-specific Transformations
    private int[] allSkillsHashCodes; // Fishing, Collection, Transformations, Common Skills.

    private Map<PlayerClass, Map<Integer, SkillLearn>> loadingClassSkillTrees;
    private Map<PlayerClass, Map<Integer, SkillLearn>> loadingTransferSkillTrees;
    private Map<Integer, SkillLearn> loadingCollectSkillTree;
    private Map<Integer, SkillLearn> loadingFishingSkillTree;
    private Map<Integer, SkillLearn> loadingPledgeSkillTree;
    private Map<Integer, SkillLearn> loadingSubClassSkillTree;
    private Map<Integer, SkillLearn> loadingSubPledgeSkillTree;
    private Map<Integer, SkillLearn> loadingTransformSkillTree;
    private Map<Integer, SkillLearn> loadingCommonSkillTree;
    private Map<Integer, SkillLearn> loadingNobleSkillTree;
    private Map<Integer, SkillLearn> loadingHeroSkillTree;
    private Map<Integer, SkillLearn> loadingGameMasterSkillTree;
    private Map<Integer, SkillLearn> loadingGameMasterAuraSkillTree;

    /** Parent class Ids are read from XML and stored in this map, to allow easy customization. */
    private Map<PlayerClass, PlayerClass> loadingParentClassMap;

    /**
     * Instantiates a new skill trees data.
     */
    protected SkillTreeData() {
        load();
    }

    @Override
    public void load() {
        loadingParentClassMap = new EnumMap<>(PlayerClass.class);
        loadingClassSkillTrees = new EnumMap<>(PlayerClass.class);
        loadingTransferSkillTrees = new EnumMap<>(PlayerClass.class);
        loadingCollectSkillTree = new HashMap<>();
        loadingFishingSkillTree = new HashMap<>();
        loadingPledgeSkillTree = new HashMap<>();
        loadingSubClassSkillTree = new HashMap<>();
        loadingSubPledgeSkillTree = new HashMap<>();
        loadingTransformSkillTree = new HashMap<>();
        loadingCommonSkillTree = new HashMap<>();
        loadingNobleSkillTree = new HashMap<>();
        loadingHeroSkillTree = new HashMap<>();
        loadingGameMasterSkillTree = new HashMap<>();
        loadingGameMasterAuraSkillTree = new HashMap<>();

        // Load files.
        parseDatapackDirectory("data/stats/players/skillTrees/", true);

        // Views, not Map.copyOf: iteration order orders the skill lists and must not vary per JVM run.
        classSkillTrees = readOnlyTrees(loadingClassSkillTrees);
        transferSkillTrees = readOnlyTrees(loadingTransferSkillTrees);
        collectSkillTree = Collections.unmodifiableMap(loadingCollectSkillTree);
        fishingSkillTree = Collections.unmodifiableMap(loadingFishingSkillTree);
        pledgeSkillTree = Collections.unmodifiableMap(loadingPledgeSkillTree);
        subClassSkillTree = Collections.unmodifiableMap(loadingSubClassSkillTree);
        subPledgeSkillTree = Collections.unmodifiableMap(loadingSubPledgeSkillTree);
        transformSkillTree = Collections.unmodifiableMap(loadingTransformSkillTree);
        commonSkillTree = Collections.unmodifiableMap(loadingCommonSkillTree);
        nobleSkillTree = Collections.unmodifiableMap(loadingNobleSkillTree);
        heroSkillTree = Collections.unmodifiableMap(loadingHeroSkillTree);
        gameMasterSkillTree = Collections.unmodifiableMap(loadingGameMasterSkillTree);
        gameMasterAuraSkillTree = Collections.unmodifiableMap(loadingGameMasterAuraSkillTree);
        final Map<PlayerClass, PlayerClass> parentClassMap = loadingParentClassMap;
        loadingParentClassMap = null;
        loadingClassSkillTrees = null;
        loadingTransferSkillTrees = null;
        loadingCollectSkillTree = null;
        loadingFishingSkillTree = null;
        loadingPledgeSkillTree = null;
        loadingSubClassSkillTree = null;
        loadingSubPledgeSkillTree = null;
        loadingTransformSkillTree = null;
        loadingCommonSkillTree = null;
        loadingNobleSkillTree = null;
        loadingHeroSkillTree = null;
        loadingGameMasterSkillTree = null;
        loadingGameMasterAuraSkillTree = null;

        // Cache the complete class skill trees.
        final Map<PlayerClass, Map<Integer, SkillLearn>> completeTrees = new EnumMap<>(PlayerClass.class);
        for (Entry<PlayerClass, Map<Integer, SkillLearn>> entry : classSkillTrees.entrySet()) {
            final Map<Integer, SkillLearn> skillTree = new LinkedHashMap<>();

            // Add all skills that belong to all classes.
            skillTree.putAll(commonSkillTree);

            final PlayerClass entryPlayerClass = entry.getKey();
            PlayerClass currentPlayerClass = entryPlayerClass;

            final List<PlayerClass> classSequence = new ArrayList<>();
            while (currentPlayerClass != null) {
                classSequence.addFirst(currentPlayerClass);
                currentPlayerClass = parentClassMap.get(currentPlayerClass);
            }

            for (PlayerClass cid : classSequence) {
                final Map<Integer, SkillLearn> classSkillTree = classSkillTrees.get(cid);
                if (classSkillTree != null) {
                    skillTree.putAll(classSkillTree);
                }
            }

            completeTrees.put(entryPlayerClass, skillTree);
        }

        completeClassSkillTree = readOnlyTrees(completeTrees);

        // Generate check arrays.
        generateCheckArrays();

        // Logs a report with skill trees info.
        report();
    }

    private static Map<PlayerClass, Map<Integer, SkillLearn>> readOnlyTrees(
            Map<PlayerClass, Map<Integer, SkillLearn>> trees) {
        trees.replaceAll((playerClass, tree) -> Collections.unmodifiableMap(tree));
        return Collections.unmodifiableMap(trees);
    }

    /**
     * Parse a skill tree file and store it into the correct skill tree.
     */
    @Override
    public void parseDocument(Document document, File file) {
        int cId = -1;
        PlayerClass playerClass = null;
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("skillTree".equalsIgnoreCase(d.getNodeName())) {
                        final Map<Integer, SkillLearn> classSkillTree = new HashMap<>();
                        final Map<Integer, SkillLearn> trasferSkillTree = new HashMap<>();
                        final String type =
                                d.getAttributes().getNamedItem("type").getNodeValue();
                        Node attr = d.getAttributes().getNamedItem("classId");
                        if (attr != null) {
                            cId = Integer.parseInt(attr.getNodeValue());
                            playerClass = PlayerClass.getPlayerClass(cId);
                        } else {
                            cId = -1;
                        }

                        attr = d.getAttributes().getNamedItem("parentClassId");
                        if (attr != null) {
                            final int parentClassId = Integer.parseInt(attr.getNodeValue());
                            if ((cId > -1)
                                    && (cId != parentClassId)
                                    && (parentClassId > -1)
                                    && !loadingParentClassMap.containsKey(playerClass)) {
                                loadingParentClassMap.put(playerClass, PlayerClass.getPlayerClass(parentClassId));
                            }
                        }

                        for (Node c = d.getFirstChild(); c != null; c = c.getNextSibling()) {
                            if ("skill".equalsIgnoreCase(c.getNodeName())) {
                                final StatSet learnSkillSet = new StatSet();
                                NamedNodeMap attrs = c.getAttributes();
                                for (int i = 0; i < attrs.getLength(); i++) {
                                    attr = attrs.item(i);
                                    learnSkillSet.set(attr.getNodeName(), attr.getNodeValue());
                                }

                                final SkillLearn skillLearn = new SkillLearn(learnSkillSet);
                                for (Node b = c.getFirstChild(); b != null; b = b.getNextSibling()) {
                                    attrs = b.getAttributes();
                                    switch (b.getNodeName()) {
                                        case "item": {
                                            skillLearn.addRequiredItem(new ItemHolder(
                                                    parseInteger(attrs, "id"), parseInteger(attrs, "count")));
                                            break;
                                        }
                                        case "preRequisiteSkill": {
                                            skillLearn.addPreReqSkill(new SkillHolder(
                                                    parseInteger(attrs, "id"), parseInteger(attrs, "lvl")));
                                            break;
                                        }
                                        case "race": {
                                            skillLearn.addRace(Race.valueOf(b.getTextContent()));
                                            break;
                                        }
                                        case "residenceId": {
                                            skillLearn.addResidenceId(Integer.parseInt(b.getTextContent()));
                                            break;
                                        }
                                        case "socialClass": {
                                            skillLearn.setSocialClass(
                                                    Enum.valueOf(SocialClass.class, b.getTextContent()));
                                            break;
                                        }
                                        case "subClassConditions": {
                                            skillLearn.addSubclassConditions(
                                                    parseInteger(attrs, "slot"), parseInteger(attrs, "lvl"));
                                            break;
                                        }
                                    }
                                }

                                final int skillHashCode =
                                        SkillData.getSkillHashCode(skillLearn.getSkillId(), skillLearn.getSkillLevel());
                                switch (type) {
                                    case "classSkillTree": {
                                        if (cId != -1) {
                                            classSkillTree.put(skillHashCode, skillLearn);
                                        } else {
                                            loadingCommonSkillTree.put(skillHashCode, skillLearn);
                                        }
                                        break;
                                    }
                                    case "transferSkillTree": {
                                        trasferSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    case "collectSkillTree": {
                                        loadingCollectSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    case "fishingSkillTree": {
                                        loadingFishingSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    case "pledgeSkillTree": {
                                        loadingPledgeSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    case "subClassSkillTree": {
                                        loadingSubClassSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    case "subPledgeSkillTree": {
                                        loadingSubPledgeSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    case "transformSkillTree": {
                                        loadingTransformSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    case "nobleSkillTree": {
                                        loadingNobleSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    case "heroSkillTree": {
                                        loadingHeroSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    case "gameMasterSkillTree": {
                                        loadingGameMasterSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    case "gameMasterAuraSkillTree": {
                                        loadingGameMasterAuraSkillTree.put(skillHashCode, skillLearn);
                                        break;
                                    }
                                    default: {
                                        log.warn("Unknown Skill Tree type: {}!", type);
                                    }
                                }
                            }
                        }

                        if (type.equals("transferSkillTree")) {
                            loadingTransferSkillTrees.put(playerClass, trasferSkillTree);
                        } else if (type.equals("classSkillTree") && (cId > -1)) {
                            if (!loadingClassSkillTrees.containsKey(playerClass)) {
                                loadingClassSkillTrees.put(playerClass, classSkillTree);
                            } else {
                                loadingClassSkillTrees.get(playerClass).putAll(classSkillTree);
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Method to get the complete skill tree for a given class id.<br>
     * Include all skills common to all classes.<br>
     * Includes all parent skill trees.
     * @param playerClass the class skill tree Id
     * @return the complete Class Skill Tree including skill trees from parent class for a given {@code playerClass}
     */
    public Map<Integer, SkillLearn> getCompleteClassSkillTree(PlayerClass playerClass) {
        return completeClassSkillTree.getOrDefault(playerClass, Collections.emptyMap());
    }

    /**
     * Gets the transfer skill tree.<br>
     * If new classes are implemented over 3rd class, we use a recursive call.
     * @param playerClass the transfer skill tree Id
     * @return the complete Transfer Skill Tree for a given {@code playerClass}
     */
    public Map<Integer, SkillLearn> getTransferSkillTree(PlayerClass playerClass) {
        if (playerClass.level() >= 3) {
            return getTransferSkillTree(playerClass.getParent());
        }

        return transferSkillTrees.get(playerClass);
    }

    /**
     * Gets the noble skill tree.
     * @return the complete Noble Skill Tree
     */
    public Map<Integer, Skill> getNobleSkillTree() {
        final Map<Integer, Skill> tree = new HashMap<>();
        final SkillData st = SkillData.getInstance();
        for (Entry<Integer, SkillLearn> e : nobleSkillTree.entrySet()) {
            tree.put(
                    e.getKey(),
                    st.getSkill(e.getValue().getSkillId(), e.getValue().getSkillLevel()));
        }

        return tree;
    }

    /**
     * Gets the hero skill tree.
     * @return the complete Hero Skill Tree
     */
    public Map<Integer, Skill> getHeroSkillTree() {
        final Map<Integer, Skill> tree = new HashMap<>();
        final SkillData st = SkillData.getInstance();
        for (Entry<Integer, SkillLearn> e : heroSkillTree.entrySet()) {
            tree.put(
                    e.getKey(),
                    st.getSkill(e.getValue().getSkillId(), e.getValue().getSkillLevel()));
        }

        return tree;
    }

    /**
     * Gets the Game Master skill tree.
     * @return the complete Game Master Skill Tree
     */
    public Map<Integer, Skill> getGMSkillTree() {
        final Map<Integer, Skill> tree = new HashMap<>();
        final SkillData st = SkillData.getInstance();
        for (Entry<Integer, SkillLearn> e : gameMasterSkillTree.entrySet()) {
            tree.put(
                    e.getKey(),
                    st.getSkill(e.getValue().getSkillId(), e.getValue().getSkillLevel()));
        }

        return tree;
    }

    /**
     * Gets the Game Master Aura skill tree.
     * @return the complete Game Master Aura Skill Tree
     */
    public Map<Integer, Skill> getGMAuraSkillTree() {
        final Map<Integer, Skill> tree = new HashMap<>();
        final SkillData st = SkillData.getInstance();
        for (Entry<Integer, SkillLearn> e : gameMasterAuraSkillTree.entrySet()) {
            tree.put(
                    e.getKey(),
                    st.getSkill(e.getValue().getSkillId(), e.getValue().getSkillLevel()));
        }

        return tree;
    }

    /**
     * Gets the available skills.
     * @param player the learning skill player
     * @param playerClass the learning skill class Id
     * @param includeByFs if {@code true} skills from Forgotten Scroll will be included
     * @param includeAutoGet if {@code true} Auto-Get skills will be included
     * @return all available skills for a given {@code player}, {@code playerClass}, {@code includeByFs} and {@code includeAutoGet}
     */
    public Collection<SkillLearn> getAvailableSkills(
            Player player, PlayerClass playerClass, boolean includeByFs, boolean includeAutoGet) {
        return getAvailableSkills(player, playerClass, includeByFs, includeAutoGet, true, player.getSkills());
    }

    /**
     * Gets the available skills.
     * @param player the learning skill player
     * @param playerClass the learning skill class Id
     * @param includeByFs if {@code true} skills from Forgotten Scroll will be included
     * @param includeAutoGet if {@code true} Auto-Get skills will be included
     * @param includeRequiredItems if {@code true} skills that have required items will be added
     * @param existingSkills the complete Map of currently known skills.
     * @return all available skills for a given {@code player}, {@code playerClass}, {@code includeByFs} and {@code includeAutoGet}
     */
    private Collection<SkillLearn> getAvailableSkills(
            Player player,
            PlayerClass playerClass,
            boolean includeByFs,
            boolean includeAutoGet,
            boolean includeRequiredItems,
            Map<Integer, Skill> existingSkills) {
        final List<SkillLearn> result = new ArrayList<>();
        final Map<Integer, SkillLearn> skills = getCompleteClassSkillTree(playerClass);
        if (skills.isEmpty()) {
            // The Skill Tree for this class is undefined.
            log.warn("Skilltree for class {} is not defined!", playerClass);
            return result;
        }

        for (SkillLearn skill : skills.values()) {
            if (((skill.getSkillId() == CommonSkill.DIVINE_INSPIRATION.getId())
                    && (!PlayerConfig.AUTO_LEARN_DIVINE_INSPIRATION && includeAutoGet)
                    && !player.isGM())) {
                continue;
            }

            if (((!includeAutoGet || !skill.isAutoGet())
                            && !skill.isLearnedByNpc()
                            && (!includeByFs || !skill.isLearnedByFS()))
                    || (player.getLevel() < skill.getGetLevel())) {
                continue;
            }

            // Forgotten Scroll requirements checked above.
            if (!includeRequiredItems && !skill.getRequiredItems().isEmpty() && !skill.isLearnedByFS()) {
                continue;
            }

            final Skill oldSkill = existingSkills.get(skill.getSkillId());
            if (oldSkill != null) {
                if (oldSkill.getLevel() == (skill.getSkillLevel() - 1)) {
                    result.add(skill);
                }
            } else if (skill.getSkillLevel() == 1) {
                result.add(skill);
            }
        }

        return result;
    }

    /**
     * Used by auto learn configuration.
     * @param player
     * @param playerClass
     * @param includeByFs if {@code true} forgotten scroll skills present in the skill tree will be added
     * @param includeAutoGet if {@code true} auto-get skills present in the skill tree will be added
     * @param includeRequiredItems if {@code true} skills that have required items will be added
     * @return a list of auto learnable skills for the player.
     */
    public Collection<Skill> getAllAvailableSkills(
            Player player,
            PlayerClass playerClass,
            boolean includeByFs,
            boolean includeAutoGet,
            boolean includeRequiredItems) {
        final Map<Integer, Skill> result = new HashMap<>();
        for (Skill skill : player.getSkills().values()) {
            // Adding only skills that can be learned by the player.
            if (isSkillAllowed(player, skill)) {
                result.put(skill.getId(), skill);
            }
        }

        // Keep learning skills until no more are available.
        Collection<SkillLearn> learnableSkills;
        Collection<SkillLearn> previousLearnableSkills = null;
        while (true) {
            learnableSkills =
                    getAvailableSkills(player, playerClass, includeByFs, includeAutoGet, includeRequiredItems, result);
            if (learnableSkills.isEmpty()) {
                break;
            }

            // Break if no new skills became learnable since last iteration.
            if (learnableSkills.equals(previousLearnableSkills)) {
                break;
            }

            for (SkillLearn skillLearn : learnableSkills) {
                final Skill skill =
                        SkillData.getInstance().getSkill(skillLearn.getSkillId(), skillLearn.getSkillLevel());
                result.put(skill.getId(), skill);
            }

            // Store reference for convergence check.
            previousLearnableSkills = learnableSkills;
        }

        return result.values();
    }

    /**
     * Gets the available auto get skills.
     * @param player the player requesting the Auto-Get skills
     * @return all the available Auto-Get skills for a given {@code player}
     */
    public List<SkillLearn> getAvailableAutoGetSkills(Player player) {
        final List<SkillLearn> result = new ArrayList<>();
        final Map<Integer, SkillLearn> skills = getCompleteClassSkillTree(player.getPlayerClass());
        if (skills.isEmpty()) {
            // The Skill Tree for this class is undefined, so we return an empty list.
            log.warn("Skill Tree for this class Id({}) is not defined!", player.getPlayerClass());
            return result;
        }

        final Race race = player.getRace();
        for (SkillLearn skill : skills.values()) {
            if (!skill.getRaces().isEmpty() && !skill.getRaces().contains(race)) {
                continue;
            }

            if (skill.isAutoGet() && (player.getLevel() >= skill.getGetLevel())) {
                final Skill oldSkill = player.getKnownSkill(skill.getSkillId());
                if (oldSkill != null) {
                    if (oldSkill.getLevel() < skill.getSkillLevel()) {
                        result.add(skill);
                    }
                } else {
                    result.add(skill);
                }
            }
        }

        return result;
    }

    /**
     * Dwarvens will get additional dwarven only fishing skills.
     * @param player the player
     * @return all the available Fishing skills for a given {@code player}
     */
    public List<SkillLearn> getAvailableFishingSkills(Player player) {
        final List<SkillLearn> result = new ArrayList<>();
        final Race playerRace = player.getRace();
        for (SkillLearn skill : fishingSkillTree.values()) {
            // If skill is Race specific and the player's race isn't allowed, skip it.
            if (!skill.getRaces().isEmpty() && !skill.getRaces().contains(playerRace)) {
                continue;
            }

            if (skill.isLearnedByNpc() && (player.getLevel() >= skill.getGetLevel())) {
                final Skill oldSkill = player.getKnownSkill(skill.getSkillId());
                if (oldSkill != null) {
                    if (oldSkill.getLevel() == (skill.getSkillLevel() - 1)) {
                        result.add(skill);
                    }
                } else if (skill.getSkillLevel() == 1) {
                    result.add(skill);
                }
            }
        }

        return result;
    }

    /**
     * Used in Gracia continent.
     * @param player the collecting skill learning player
     * @return all the available Collecting skills for a given {@code player}
     */
    public List<SkillLearn> getAvailableCollectSkills(Player player) {
        final List<SkillLearn> result = new ArrayList<>();
        for (SkillLearn skill : collectSkillTree.values()) {
            final Skill oldSkill = player.getKnownSkill(skill.getSkillId());
            if (oldSkill != null) {
                if (oldSkill.getLevel() == (skill.getSkillLevel() - 1)) {
                    result.add(skill);
                }
            } else if (skill.getSkillLevel() == 1) {
                result.add(skill);
            }
        }

        return result;
    }

    /**
     * Gets the available transfer skills.
     * @param player the transfer skill learning player
     * @return all the available Transfer skills for a given {@code player}
     */
    public List<SkillLearn> getAvailableTransferSkills(Player player) {
        final List<SkillLearn> result = new ArrayList<>();
        PlayerClass playerClass = player.getPlayerClass();

        // If new classes are implemented over 3rd class, a different way should be implemented.
        if (playerClass.level() == 3) {
            playerClass = playerClass.getParent();
        }

        if (!transferSkillTrees.containsKey(playerClass)) {
            return result;
        }

        for (SkillLearn skill : transferSkillTrees.get(playerClass).values()) {
            // If player doesn't know this transfer skill:
            if (player.getKnownSkill(skill.getSkillId()) == null) {
                result.add(skill);
            }
        }

        return result;
    }

    /**
     * Some transformations are not available for some races.
     * @param player the transformation skill learning player
     * @return all the available Transformation skills for a given {@code player}
     */
    public List<SkillLearn> getAvailableTransformSkills(Player player) {
        final List<SkillLearn> result = new ArrayList<>();
        final Race race = player.getRace();
        for (SkillLearn skill : transformSkillTree.values()) {
            if ((player.getLevel() >= skill.getGetLevel())
                    && (skill.getRaces().isEmpty() || skill.getRaces().contains(race))) {
                final Skill oldSkill = player.getKnownSkill(skill.getSkillId());
                if (oldSkill != null) {
                    if (oldSkill.getLevel() == (skill.getSkillLevel() - 1)) {
                        result.add(skill);
                    }
                } else if (skill.getSkillLevel() == 1) {
                    result.add(skill);
                }
            }
        }

        return result;
    }

    /**
     * Gets the available pledge skills.
     * @param clan the pledge skill learning clan
     * @return all the available Clan skills for a given {@code clan}
     */
    public List<SkillLearn> getAvailablePledgeSkills(Clan clan) {
        final List<SkillLearn> result = new ArrayList<>();
        for (SkillLearn skill : pledgeSkillTree.values()) {
            if (!skill.isResidencialSkill() && (clan.getLevel() >= skill.getGetLevel())) {
                final Skill oldSkill = clan.getSkills().get(skill.getSkillId());
                if (oldSkill != null) {
                    if ((oldSkill.getLevel() + 1) == skill.getSkillLevel()) {
                        result.add(skill);
                    }
                } else if (skill.getSkillLevel() == 1) {
                    result.add(skill);
                }
            }
        }

        return result;
    }

    /**
     * Gets the available pledge skills.
     * @param clan the pledge skill learning clan
     * @param includeSquad if squad skill will be added too
     * @return all the available pledge skills for a given {@code clan}
     */
    public Map<Integer, SkillLearn> getMaxPledgeSkills(Clan clan, boolean includeSquad) {
        final Map<Integer, SkillLearn> result = new HashMap<>();
        for (SkillLearn skill : pledgeSkillTree.values()) {
            if (!skill.isResidencialSkill() && (clan.getLevel() >= skill.getGetLevel())) {
                final Skill oldSkill = clan.getSkills().get(skill.getSkillId());
                if ((oldSkill == null) || (oldSkill.getLevel() < skill.getSkillLevel())) {
                    result.put(skill.getSkillId(), skill);
                }
            }
        }

        if (includeSquad) {
            for (SkillLearn skill : subPledgeSkillTree.values()) {
                if ((clan.getLevel() >= skill.getGetLevel())) {
                    final Skill oldSkill = clan.getSkills().get(skill.getSkillId());
                    if ((oldSkill == null) || (oldSkill.getLevel() < skill.getSkillLevel())) {
                        result.put(skill.getSkillId(), skill);
                    }
                }
            }
        }

        return result;
    }

    /**
     * Gets the available sub pledge skills.
     * @param clan the sub-pledge skill learning clan
     * @return all the available Sub-Pledge skills for a given {@code clan}
     */
    public List<SkillLearn> getAvailableSubPledgeSkills(Clan clan) {
        final List<SkillLearn> result = new ArrayList<>();
        for (SkillLearn skill : subPledgeSkillTree.values()) {
            if ((clan.getLevel() >= skill.getGetLevel())
                    && clan.getSkills().isNextForAnyUnit(skill.getSkillId(), skill.getSkillLevel())) {
                result.add(skill);
            }
        }

        return result;
    }

    /**
     * Gets the available sub class skills.
     * @param player the sub-class skill learning player
     * @return all the available Sub-Class skills for a given {@code player}
     */
    public List<SkillLearn> getAvailableSubClassSkills(Player player) {
        final List<SkillLearn> result = new ArrayList<>();
        for (SkillLearn skill : subClassSkillTree.values()) {
            if (player.getLevel() >= skill.getGetLevel()) {
                List<SubClassData> subClassConds = null;
                for (Subclass subClass : PlayerClasses.of(player).getAll().values()) {
                    subClassConds = skill.getSubClassConditions();
                    if (!subClassConds.isEmpty()
                            && (subClass.getClassIndex() <= subClassConds.size())
                            && (subClass.getClassIndex()
                                    == subClassConds
                                            .get(subClass.getClassIndex() - 1)
                                            .getSlot())
                            && (subClassConds.get(subClass.getClassIndex() - 1).getLvl() <= subClass.getLevel())) {
                        final Skill oldSkill = player.getKnownSkill(skill.getSkillId());
                        if (oldSkill != null) {
                            if (oldSkill.getLevel() == (skill.getSkillLevel() - 1)) {
                                result.add(skill);
                            }
                        } else if (skill.getSkillLevel() == 1) {
                            result.add(skill);
                        }
                    }
                }
            }
        }

        return result;
    }

    /**
     * Gets the available residential skills.
     * @param residenceId the id of the Castle, Fort, Territory
     * @return all the available Residential skills for a given {@code residenceId}
     */
    public List<SkillLearn> getAvailableResidentialSkills(int residenceId) {
        final List<SkillLearn> result = new ArrayList<>();
        for (SkillLearn skill : pledgeSkillTree.values()) {
            if (skill.isResidencialSkill() && skill.getResidenceIds().contains(residenceId)) {
                result.add(skill);
            }
        }

        return result;
    }

    /**
     * What a trainer of these skills shows the player now. Both the window and the packet that learns go by this list: a
     * skill that is only taught by a scroll, belongs to a castle or needs a higher clan is in the tree, but not here.
     */
    public Collection<SkillLearn> getOffered(SkillTreeKind skillType, Player player) {
        final Clan clan = player.getClan();
        return switch (skillType) {
            case CLASS -> getAvailableSkills(player, player.getLearningClass(), false, false);
            case FISHING -> getAvailableFishingSkills(player);
            case COLLECT -> getAvailableCollectSkills(player);
            case TRANSFER -> getAvailableTransferSkills(player);
            case TRANSFORM -> getAvailableTransformSkills(player);
            case SUBCLASS -> getAvailableSubClassSkills(player);
            case PLEDGE -> clan == null ? List.of() : getAvailablePledgeSkills(clan);
            case SUBPLEDGE -> clan == null ? List.of() : getAvailableSubPledgeSkills(clan);
        };
    }

    /** @return {@code null} when a trainer of these skills does not offer this one now */
    public SkillLearn findOffered(SkillTreeKind skillType, int id, int lvl, Player player) {
        return getOffered(skillType, player).stream()
                .filter(offered -> (offered.getSkillId() == id) && (offered.getSkillLevel() == lvl))
                .findFirst()
                .orElse(null);
    }

    /**
     * Just a wrapper for all skill trees.
     * @param skillType the skill type
     * @param id the skill Id
     * @param lvl the skill level
     * @param player the player learning the skill
     * @return the skill learn for the specified parameters
     */
    public SkillLearn getSkillLearn(SkillTreeKind skillType, int id, int lvl, Player player) {
        SkillLearn sl = null;
        switch (skillType) {
            case CLASS: {
                sl = getClassSkill(id, lvl, player.getLearningClass());
                break;
            }
            case TRANSFORM: {
                sl = getTransformSkill(id, lvl);
                break;
            }
            case FISHING: {
                sl = getFishingSkill(id, lvl);
                break;
            }
            case PLEDGE: {
                sl = getPledgeSkill(id, lvl);
                break;
            }
            case SUBPLEDGE: {
                sl = getSubPledgeSkill(id, lvl);
                break;
            }
            case TRANSFER: {
                sl = getTransferSkill(id, lvl, player.getPlayerClass());
                break;
            }
            case SUBCLASS: {
                sl = getSubClassSkill(id, lvl);
                break;
            }
            case COLLECT: {
                sl = getCollectSkill(id, lvl);
                break;
            }
        }

        return sl;
    }

    /**
     * Gets the transform skill.
     * @param id the transformation skill Id
     * @param lvl the transformation skill level
     * @return the transform skill from the Transform Skill Tree for a given {@code id} and {@code lvl}
     */
    public SkillLearn getTransformSkill(int id, int lvl) {
        return transformSkillTree.get(SkillData.getSkillHashCode(id, lvl));
    }

    /**
     * Gets the class skill.
     * @param id the class skill Id
     * @param lvl the class skill level.
     * @param playerClass the class skill tree Id
     * @return the class skill from the Class Skill Trees for a given {@code playerClass}, {@code id} and {@code lvl}
     */
    public SkillLearn getClassSkill(int id, int lvl, PlayerClass playerClass) {
        return getCompleteClassSkillTree(playerClass).get(SkillData.getSkillHashCode(id, lvl));
    }

    /**
     * Gets the fishing skill.
     * @param id the fishing skill Id
     * @param lvl the fishing skill level
     * @return Fishing skill from the Fishing Skill Tree for a given {@code id} and {@code lvl}
     */
    public SkillLearn getFishingSkill(int id, int lvl) {
        return fishingSkillTree.get(SkillData.getSkillHashCode(id, lvl));
    }

    /**
     * Gets the pledge skill.
     * @param id the pledge skill Id
     * @param lvl the pledge skill level
     * @return the pledge skill from the Clan Skill Tree for a given {@code id} and {@code lvl}
     */
    public SkillLearn getPledgeSkill(int id, int lvl) {
        return pledgeSkillTree.get(SkillData.getSkillHashCode(id, lvl));
    }

    /**
     * Gets the sub pledge skill.
     * @param id the sub-pledge skill Id
     * @param lvl the sub-pledge skill level
     * @return the sub-pledge skill from the Sub-Pledge Skill Tree for a given {@code id} and {@code lvl}
     */
    public SkillLearn getSubPledgeSkill(int id, int lvl) {
        return subPledgeSkillTree.get(SkillData.getSkillHashCode(id, lvl));
    }

    /**
     * Gets the transfer skill.
     * @param id the transfer skill Id
     * @param lvl the transfer skill level.
     * @param playerClass the transfer skill tree Id
     * @return the transfer skill from the Transfer Skill Trees for a given {@code playerClass}, {@code id} and {@code lvl}
     */
    public SkillLearn getTransferSkill(int id, int lvl, PlayerClass playerClass) {
        if (playerClass.getParent() != null) {
            final PlayerClass parentId = playerClass.getParent();
            if (transferSkillTrees.get(parentId) != null) {
                return transferSkillTrees.get(parentId).get(SkillData.getSkillHashCode(id, lvl));
            }
        }

        return null;
    }

    /**
     * Gets the sub class skill.
     * @param id the sub-class skill Id
     * @param lvl the sub-class skill level
     * @return the sub-class skill from the Sub-Class Skill Tree for a given {@code id} and {@code lvl}
     */
    public SkillLearn getSubClassSkill(int id, int lvl) {
        return subClassSkillTree.get(SkillData.getSkillHashCode(id, lvl));
    }

    /**
     * Gets the common skill.
     * @param id the common skill Id.
     * @param lvl the common skill level
     * @return the common skill from the Common Skill Tree for a given {@code id} and {@code lvl}
     */
    public SkillLearn getCommonSkill(int id, int lvl) {
        return commonSkillTree.get(SkillData.getSkillHashCode(id, lvl));
    }

    /**
     * Gets the collect skill.
     * @param id the collect skill Id
     * @param lvl the collect skill level
     * @return the collect skill from the Collect Skill Tree for a given {@code id} and {@code lvl}
     */
    public SkillLearn getCollectSkill(int id, int lvl) {
        return collectSkillTree.get(SkillData.getSkillHashCode(id, lvl));
    }

    /**
     * Gets the minimum level for new skill.
     * @param player the player that requires the minimum level
     * @param skillTree the skill tree to search the minimum get level
     * @return the minimum level for a new skill for a given {@code player} and {@code skillTree}
     */
    public int getMinLevelForNewSkill(Player player, Map<Integer, SkillLearn> skillTree) {
        int minLevel = 0;
        if (skillTree.isEmpty()) {
            log.warn("SkillTree is not defined for getMinLevelForNewSkill!");
        } else {
            for (SkillLearn s : skillTree.values()) {
                if (s.isLearnedByNpc()
                        && (player.getLevel() < s.getGetLevel())
                        && ((minLevel == 0) || (minLevel > s.getGetLevel()))) {
                    minLevel = s.getGetLevel();
                }
            }
        }

        return minLevel;
    }

    /**
     * Checks if is hero skill.
     * @param skillId the Id of the skill to check
     * @param skillLevel the level of the skill to check, if it's -1 only Id will be checked
     * @return {@code true} if the skill is present in the Hero Skill Tree, {@code false} otherwise
     */
    public boolean isHeroSkill(int skillId, int skillLevel) {
        if (heroSkillTree.containsKey(SkillData.getSkillHashCode(skillId, skillLevel))) {
            return true;
        }

        for (SkillLearn skill : heroSkillTree.values()) {
            if ((skill.getSkillId() == skillId) && (skillLevel == -1)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Checks if is GM skill.
     * @param skillId the Id of the skill to check
     * @param skillLevel the level of the skill to check, if it's -1 only Id will be checked
     * @return {@code true} if the skill is present in the Game Master Skill Trees, {@code false} otherwise
     */
    public boolean isGMSkill(int skillId, int skillLevel) {
        if (skillLevel <= 0) {
            return gameMasterSkillTree.values().stream().anyMatch(s -> s.getSkillId() == skillId) //
                    || gameMasterAuraSkillTree.values().stream().anyMatch(s -> s.getSkillId() == skillId);
        }

        final int hashCode = SkillData.getSkillHashCode(skillId, skillLevel);
        return gameMasterSkillTree.containsKey(hashCode) || gameMasterAuraSkillTree.containsKey(hashCode);
    }

    /**
     * Checks if a skill is a Clan skill.
     * @param skillId the Id of the skill to check
     * @param skillLevel the level of the skill to check
     * @return {@code true} if the skill is present in the Clan or Subpledge Skill Trees, {@code false} otherwise
     */
    public boolean isClanSkill(int skillId, int skillLevel) {
        final int hashCode = SkillData.getSkillHashCode(skillId, skillLevel);
        return pledgeSkillTree.containsKey(hashCode) || subPledgeSkillTree.containsKey(hashCode);
    }

    /**
     * Adds the skills.
     * @param gmchar the player to add the Game Master skills
     * @param auraSkills if {@code true} it will add "GM Aura" skills, else will add the "GM regular" skills
     */
    public void addSkills(Player gmchar, boolean auraSkills) {
        final Collection<SkillLearn> skills =
                auraSkills ? gameMasterAuraSkillTree.values() : gameMasterSkillTree.values();
        final SkillData st = SkillData.getInstance();
        for (SkillLearn sl : skills) {
            gmchar.addSkill(
                    st.getSkill(sl.getSkillId(), sl.getSkillLevel()), false); // Don't Save GM skills to database.
        }
    }

    /**
     * Create and store hash values for skills for easy and fast checks.
     */
    private void generateCheckArrays() {
        int index;
        int[] skillHashes;

        // Class-specific skills.
        Map<Integer, SkillLearn> skillLearnMap;
        final Set<PlayerClass> playerClassSet = classSkillTrees.keySet();
        final Map<Integer, int[]> byClassId = new HashMap<>(playerClassSet.size());
        for (PlayerClass playerClass : playerClassSet) {
            index = 0;
            skillLearnMap = new HashMap<>(getCompleteClassSkillTree(playerClass));
            skillHashes = new int[skillLearnMap.size()];
            for (int skillHash : skillLearnMap.keySet()) {
                skillHashes[index++] = skillHash;
            }

            skillLearnMap.clear();
            Arrays.sort(skillHashes);
            byClassId.put(playerClass.getId(), skillHashes);
        }

        // Race-specific skills from Fishing and Transformation skill trees.
        final List<Integer> skillHashList = new ArrayList<>();
        final Map<Integer, int[]> byRace = new HashMap<>(Race.values().length);
        for (Race race : Race.values()) {
            for (SkillLearn skillLearn : fishingSkillTree.values()) {
                if (skillLearn.getRaces().contains(race)) {
                    skillHashList.add(SkillData.getSkillHashCode(skillLearn.getSkillId(), skillLearn.getSkillLevel()));
                }
            }

            for (SkillLearn skillLearn : transformSkillTree.values()) {
                if (skillLearn.getRaces().contains(race)) {
                    skillHashList.add(SkillData.getSkillHashCode(skillLearn.getSkillId(), skillLearn.getSkillLevel()));
                }
            }

            index = 0;
            skillHashes = new int[skillHashList.size()];
            for (int skillHash : skillHashList) {
                skillHashes[index++] = skillHash;
            }

            Arrays.sort(skillHashes);
            byRace.put(race.ordinal(), skillHashes);
            skillHashList.clear();
        }

        // Skills available for all classes and races.
        for (SkillLearn skillLearn : commonSkillTree.values()) {
            if (skillLearn.getRaces().isEmpty()) {
                skillHashList.add(SkillData.getSkillHashCode(skillLearn.getSkillId(), skillLearn.getSkillLevel()));
            }
        }

        for (SkillLearn skillLearn : fishingSkillTree.values()) {
            if (skillLearn.getRaces().isEmpty()) {
                skillHashList.add(SkillData.getSkillHashCode(skillLearn.getSkillId(), skillLearn.getSkillLevel()));
            }
        }

        for (SkillLearn skillLearn : transformSkillTree.values()) {
            if (skillLearn.getRaces().isEmpty()) {
                skillHashList.add(SkillData.getSkillHashCode(skillLearn.getSkillId(), skillLearn.getSkillLevel()));
            }
        }

        for (SkillLearn skillLearn : collectSkillTree.values()) {
            skillHashList.add(SkillData.getSkillHashCode(skillLearn.getSkillId(), skillLearn.getSkillLevel()));
        }

        final int[] allHashes = new int[skillHashList.size()];
        int hashIndex = 0;
        for (int skillHash : skillHashList) {
            allHashes[hashIndex++] = skillHash;
        }

        Arrays.sort(allHashes);
        skillsByClassIdHashCodes = Map.copyOf(byClassId);
        skillsByRaceHashCodes = Map.copyOf(byRace);
        allSkillsHashCodes = allHashes;
    }

    /**
     * Verify if the give skill is valid for the given player.<br>
     * GM's skills are excluded for GM players
     * @param player the player to verify the skill
     * @param skill the skill to be verified
     * @return {@code true} if the skill is allowed to the given player
     */
    public boolean isSkillAllowed(Player player, Skill skill) {
        if (skill.isExcludedFromCheck()) {
            return true;
        }

        if (player.isGM() && skill.isGMSkill()) {
            return true;
        }

        final int maxLevel = SkillData.getInstance().getMaxLevel(skill.getId());
        final int hashCode = SkillData.getSkillHashCode(skill.getId(), Math.min(skill.getLevel(), maxLevel));
        if (Arrays.binarySearch(
                        skillsByClassIdHashCodes.get(player.getPlayerClass().getId()), hashCode)
                >= 0) {
            return true;
        }

        if (Arrays.binarySearch(skillsByRaceHashCodes.get(player.getRace().ordinal()), hashCode) >= 0) {
            return true;
        }

        if (Arrays.binarySearch(allSkillsHashCodes, hashCode) >= 0) {
            return true;
        }

        // Exclude Transfer Skills from this check.
        return getTransferSkill(skill.getId(), Math.min(skill.getLevel(), maxLevel), player.getPlayerClass()) != null;
    }

    /**
     * Logs current Skill Trees skills count.
     */
    private void report() {
        int classSkillTreeCount = 0;
        for (Map<Integer, SkillLearn> classSkillTree : classSkillTrees.values()) {
            classSkillTreeCount += classSkillTree.size();
        }

        int trasferSkillTreeCount = 0;
        for (Map<Integer, SkillLearn> trasferSkillTree : transferSkillTrees.values()) {
            trasferSkillTreeCount += trasferSkillTree.size();
        }

        int dwarvenOnlyFishingSkillCount = 0;
        for (SkillLearn fishSkill : fishingSkillTree.values()) {
            if (fishSkill.getRaces().contains(Race.DWARF)) {
                dwarvenOnlyFishingSkillCount++;
            }
        }

        int resSkillCount = 0;
        for (SkillLearn pledgeSkill : pledgeSkillTree.values()) {
            if (pledgeSkill.isResidencialSkill()) {
                resSkillCount++;
            }
        }

        final String className = getClass().getSimpleName();
        log.info(
                "{}: Loaded {} Class Skills for {} class skill trees.",
                className,
                classSkillTreeCount,
                classSkillTrees.size());
        log.info("{}: Loaded {} sub-class skills.", className, subClassSkillTree.size());
        log.info(
                "{}: Loaded {} transfer skills for {} transfer skill trees.",
                className,
                trasferSkillTreeCount,
                transferSkillTrees.size());
        log.info(
                "{}: Loaded {} fishing skills, {} Dwarven only fishing skills.",
                className,
                fishingSkillTree.size(),
                dwarvenOnlyFishingSkillCount);
        log.info("{}: Loaded {} collect skills.", className, collectSkillTree.size());
        log.info(
                "{}: Loaded {} clan skills, {} for clan and {} residential.",
                className,
                pledgeSkillTree.size(),
                (pledgeSkillTree.size() - resSkillCount),
                resSkillCount);
        log.info("{}: Loaded {} sub-pledge skills.", className, subPledgeSkillTree.size());
        log.info("{}: Loaded {} transform skills.", className, transformSkillTree.size());
        log.info("{}: Loaded {} noble skills.", className, nobleSkillTree.size());
        log.info("{}: Loaded {} hero skills.", className, heroSkillTree.size());
        log.info("{}: Loaded {} game master skills.", className, gameMasterSkillTree.size());
        log.info("{}: Loaded {} game master aura skills.", className, gameMasterAuraSkillTree.size());
        final int commonSkills = commonSkillTree.size();
        if (commonSkills > 0) {
            log.info("{}: Loaded {} common skills.", className, commonSkills);
        }
    }

    /**
     * Gets the single instance of SkillTreesData.
     * @return the only instance of this class
     */
    public static SkillTreeData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    /**
     * Singleton holder for the SkillTreesData class.
     */
    private static class SingletonHolder {
        protected static final SkillTreeData INSTANCE = new SkillTreeData();
    }
}
