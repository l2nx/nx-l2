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
import app.l2nx.highfive.config.custom.RebirthConfig;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowScreenMessage;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MagicSkillUse;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SocialAction;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntMaps;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Manages the complete rebirth system lifecycle for players.<br>
 * Handles rebirth requests, skill selection, persistence, rewards, visual effects and related UI windows.
 * <ul>
 * <li>Processes rebirth validation and rebirth execution.</li>
 * <li>Loads, grants, resets and persists selected rebirth skills.</li>
 * <li>Builds dynamic HTML windows for rebirth menus and skill previews.</li>
 * <li>Applies configured announcements, screen messages and visual effects.</li>
 * </ul>
 * @author BazookaRpm
 */
@Slf4j
@Component
@SingleWriter
public final class RebirthManager {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static RebirthManager instance;

    private static final int SKILLS_PER_ROW = 3;
    private static final int SKILL_ICON_PADDING_THRESHOLD = 1000;

    private static final String REBIRTH_BUSY_MESSAGE = "A rebirth operation is already in progress.";

    private static final String CLASS_LIST_FILE = "data/stats/players/classList.xml";

    private Int2IntMap rootClassIds = Int2IntMaps.EMPTY_MAP;

    private final IntSet rebirthOperationsInProgress = new IntOpenHashSet();
    private final IntSet rebirthSkillOperationsInProgress = new IntOpenHashSet();

    public RebirthManager() {
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        rootClassIds = loadRootClassIds();
    }

    private boolean isStartingClassSkill(Player player, Skill skill) {
        if ((player == null) || (skill == null)) {
            return false;
        }

        final int rootClassId = getRootClassId(player.getBaseClass());
        final PlayerClass rootClass = PlayerClass.getPlayerClass(rootClassId);
        if (rootClass == null) {
            return false;
        }

        return isSkillInTree(skill, SkillTreeData.getInstance().getCompleteClassSkillTree(rootClass));
    }

    private boolean isTransferSkill(Player player, Skill skill) {
        if ((player == null) || (skill == null)) {
            return false;
        }

        final PlayerClass playerClass = PlayerClass.getPlayerClass(player.getBaseClass());
        if (playerClass == null) {
            return false;
        }

        return isSkillInTree(skill, SkillTreeData.getInstance().getTransferSkillTree(playerClass));
    }

    private boolean isFishingSkill(Skill skill) {
        return isSkillInTree(skill, SkillTreeData.getInstance().getFishingSkillTree());
    }

    private boolean isNobleSkill(Skill skill) {
        return isSkillInTree(skill, SkillTreeData.getInstance().getNobleSkillTree());
    }

    private boolean isHeroSkill(Skill skill) {
        return isSkillInTree(skill, SkillTreeData.getInstance().getHeroSkillTree());
    }

    private boolean isClanSkill(Skill skill) {
        return isSkillInTree(skill, SkillTreeData.getInstance().getPledgeSkillTree());
    }

    private boolean isCollectSkill(Skill skill) {
        return isSkillInTree(skill, SkillTreeData.getInstance().getCollectSkillTree());
    }

    private boolean isSubClassSkill(Skill skill) {
        return isSkillInTree(skill, SkillTreeData.getInstance().getSubClassSkillTree());
    }

    private boolean isSubPledgeSkill(Skill skill) {
        return isSkillInTree(skill, SkillTreeData.getInstance().getSubPledgeSkillTree());
    }

    private boolean isTransformSkill(Skill skill) {
        return isSkillInTree(skill, SkillTreeData.getInstance().getTransformSkillTree());
    }

    private boolean isProtectedByGroup(Player player, Skill skill) {
        if ((player == null) || (skill == null)) {
            return false;
        }

        for (String group : RebirthConfig.REBIRTH_DELETE_PROTECTED_SKILL_GROUPS) {
            switch (group) {
                case "STARTING_CLASS": {
                    if (isStartingClassSkill(player, skill)) {
                        return true;
                    }
                    break;
                }
                case "FISHING": {
                    if (isFishingSkill(skill)) {
                        return true;
                    }
                    break;
                }
                case "NOBLE": {
                    if (isNobleSkill(skill)) {
                        return true;
                    }
                    break;
                }
                case "HERO": {
                    if (isHeroSkill(skill)) {
                        return true;
                    }
                    break;
                }
                case "CLAN": {
                    if (isClanSkill(skill)) {
                        return true;
                    }
                    break;
                }
                case "COLLECT": {
                    if (isCollectSkill(skill)) {
                        return true;
                    }
                    break;
                }
                case "SUBCLASS": {
                    if (isSubClassSkill(skill)) {
                        return true;
                    }
                    break;
                }
                case "SUBPLEDGE": {
                    if (isSubPledgeSkill(skill)) {
                        return true;
                    }
                    break;
                }
                case "TRANSFER": {
                    if (isTransferSkill(player, skill)) {
                        return true;
                    }
                    break;
                }
                case "TRANSFORM": {
                    if (isTransformSkill(skill)) {
                        return true;
                    }
                    break;
                }
            }
        }
        return false;
    }

    private int getScreenMessagePosition(String position) {
        if (position == null) {
            return 2;
        }

        switch (position) {
            case "TOP_LEFT": {
                return 1;
            }
            case "TOP_RIGHT": {
                return 3;
            }
            case "MIDDLE_LEFT": {
                return 4;
            }
            case "MIDDLE_CENTER": {
                return 5;
            }
            case "MIDDLE_RIGHT": {
                return 6;
            }
            case "BOTTOM_CENTER": {
                return 7;
            }
            case "BOTTOM_RIGHT": {
                return 8;
            }
            case "TOP_CENTER":
            default: {
                return 2;
            }
        }
    }

    private String buildAcquiredSkillsHtml(
            Player player,
            List<Integer> selectedSkills,
            Map<Integer, String> skillDefinitionMap,
            boolean showResetButton) {
        if (selectedSkills.isEmpty()) {
            return "<center><font color=\"AAAAAA\">You don't have any skills selected yet.</font></center>";
        }

        final StringBuilder htmlBuilder = new StringBuilder();
        htmlBuilder.append("<table width=270 border=0 cellpadding=2 cellspacing=2><tr>");
        int column = 0;
        for (int skillId : selectedSkills) {
            final String definition = getSkillDefinition(skillDefinitionMap, skillId);
            if (definition == null) {
                log.warn(
                        "Selected rebirth skill definition was not found while building acquired skills HTML:"
                                + " playerId={} playerName={} skillId={}",
                        player.getObjectId(),
                        player.getName(),
                        skillId);
                continue;
            }

            final int skillLevel = getSkillLevel(definition);
            final Skill skill = SkillData.getInstance().getSkill(skillId, skillLevel);
            if (skill == null) {
                log.warn(
                        "Selected rebirth skill was not found while building acquired skills HTML: playerId={}"
                                + " playerName={} skillId={} skillLevel={} definition={}",
                        player.getObjectId(),
                        player.getName(),
                        skillId,
                        skillLevel,
                        definition);
                continue;
            }

            final int itemCost = getSkillCost(definition);
            if (column == SKILLS_PER_ROW) {
                htmlBuilder.append("</tr><tr>");
                column = 0;
            }

            final String icon = (skillId < SKILL_ICON_PADDING_THRESHOLD) ? ("0" + skillId) : String.valueOf(skillId);
            htmlBuilder.append("<td width=90 align=center>");
            htmlBuilder.append("<img src=\"icon.skill").append(icon).append("\" width=32 height=32><br1>");
            htmlBuilder
                    .append("<font color=\"FFDD99\">")
                    .append(skill.getName())
                    .append("</font><br1>");
            htmlBuilder
                    .append("<font color=\"FFFF99\">Lv. ")
                    .append(skill.getLevel())
                    .append("</font><br1>");
            htmlBuilder.append("<font color=\"99FF99\">Cost: ").append(itemCost).append("</font><br1>");

            if (showResetButton) {
                htmlBuilder
                        .append("<button value=\"Reset\" action=\"bypass -h rebirth_resetSkill ")
                        .append(skillId)
                        .append("\" width=65 height=18 back=\"L2UI_CT1.Button_DF_Down\""
                                + " fore=\"L2UI_CT1.Button_DF\"><br1>");
            }

            htmlBuilder.append("</td>");
            column++;
        }

        htmlBuilder.append("</tr></table>");
        return htmlBuilder.toString();
    }

    private List<String> getSkillPool(Player player) {
        return player.getPlayerClass().isMage()
                ? RebirthConfig.REBIRTH_MAGE_SKILLS
                : RebirthConfig.REBIRTH_FIGHTER_SKILLS;
    }

    private Map<Integer, String> createSkillDefinitionMap(List<String> skillDefinitions, Player player) {
        final Map<Integer, String> skillDefinitionMap = new HashMap<>();
        for (String definition : skillDefinitions) {
            final int skillId = getSkillId(definition);
            if (skillId <= 0) {
                log.warn(
                        "Skipping invalid rebirth skill definition while building index: playerId={} playerName={}"
                                + " definition={}",
                        player.getObjectId(),
                        player.getName(),
                        definition);
                continue;
            }

            final String previous = skillDefinitionMap.put(Integer.valueOf(skillId), definition);
            if (previous != null) {
                log.warn(
                        "Duplicate rebirth skill definition detected while building index: playerId={} playerName={}"
                                + " skillId={} previousDefinition={} newDefinition={}",
                        player.getObjectId(),
                        player.getName(),
                        skillId,
                        previous,
                        definition);
            }
        }
        return skillDefinitionMap;
    }

    private Set<Integer> createSkillSet(List<Integer> skills) {
        return new HashSet<>(skills);
    }

    private List<Integer> loadValidatedSelectedSkills(Player player, Map<Integer, String> skillDefinitionMap) {
        return validatedSelectedSkills(player, skillDefinitionMap, getSelectedSkills(player));
    }

    private List<Integer> validatedSelectedSkills(
            Player player, Map<Integer, String> skillDefinitionMap, List<Integer> storedSkills) {
        final int playerId = player.getObjectId();
        if (storedSkills.isEmpty()) {
            return storedSkills;
        }

        final List<Integer> validSkills = new ArrayList<>(storedSkills.size());
        boolean changed = false;
        for (int skillId : storedSkills) {
            if (skillDefinitionMap.containsKey(Integer.valueOf(skillId))) {
                validSkills.add(Integer.valueOf(skillId));
            } else {
                changed = true;
                log.warn(
                        "Removing stale rebirth skill from persisted selection: playerId={} playerName={} skillId={}",
                        playerId,
                        player.getName(),
                        skillId);
            }
        }

        if (changed) {
            saveSelectedSkills(player, validSkills);
        }
        return validSkills;
    }

    private String getSkillDefinition(Map<Integer, String> skillDefinitionMap, int skillId) {
        return skillDefinitionMap.get(Integer.valueOf(skillId));
    }

    /** Returns {@code 0} when the definition is malformed. */
    private int getSkillId(String definition) {
        final String[] parts = definition.split(",");
        if (parts.length < 2) {
            return 0;
        }

        try {
            return Integer.parseInt(parts[0].trim());
        } catch (NumberFormatException e) {
            log.warn("Failed to parse rebirth skill id from definition: definition={}", definition, e);
            return 0;
        }
    }

    /** Returns {@code 1} when the definition is malformed. */
    private int getSkillLevel(String definition) {
        final String[] parts = definition.split(",");
        if (parts.length < 2) {
            return 1;
        }

        try {
            return Integer.parseInt(parts[1].trim());
        } catch (NumberFormatException e) {
            log.warn("Failed to parse rebirth skill level from definition: definition={}", definition, e);
            return 1;
        }
    }

    /** Returns {@code 1} when the definition is malformed. */
    private int getSkillCost(String definition) {
        final String[] parts = definition.split(",");
        if (parts.length < 3) {
            return 1;
        }

        try {
            return Math.max(1, Integer.parseInt(parts[2].trim()));
        } catch (NumberFormatException e) {
            log.warn("Failed to parse rebirth skill cost from definition: definition={}", definition, e);
            return 1;
        }
    }

    private int getRefundAmount(int itemCost) {
        switch (RebirthConfig.REBIRTH_SKILL_REFUND_MODE) {
            case "FULL":
                return itemCost;
            case "MID":
                return itemCost / 2;
            default:
                return 0;
        }
    }

    private long getItemCount(Player player, int itemId) {
        final Item item = player.getInventory().getItemByItemId(itemId);
        return item != null ? item.getCount() : 0;
    }

    public void displaySkillSelectionWindow(Player player, int objectId) {
        WorldPartition.assertOwner();
        final int rebirthCount = getRebirthLevel(player);
        if (rebirthCount <= 0) {
            player.sendMessage("You must perform at least one Rebirth before selecting skills.");
            return;
        }

        final List<String> skillDefinitions = getSkillPool(player);
        final Map<Integer, String> skillDefinitionMap = createSkillDefinitionMap(skillDefinitions, player);
        if (skillDefinitionMap.isEmpty()) {
            player.sendMessage("There are no skills configured for your class. Contact an administrator.");
            return;
        }

        final List<Integer> selectedSkills = loadValidatedSelectedSkills(player, skillDefinitionMap);
        final Set<Integer> selectedSkillSet = createSkillSet(selectedSkills);
        final int allowedSkills = Math.min(rebirthCount, RebirthConfig.REBIRTH_MAX_SELECTED_SKILLS);
        final HtmlDialog html = new HtmlDialog(objectId);
        final StringBuilder htmlBuilder = new StringBuilder();

        htmlBuilder.append("<html><body><center>");
        htmlBuilder.append("<title>Select your Rebirth Skills</title>");
        htmlBuilder
                .append("<br><font color=LEVEL>Maximum allowed: ")
                .append(allowedSkills)
                .append(" skill(s)</font><br1>");
        htmlBuilder
                .append("<font color=99FF99>Tokens available: ")
                .append(getItemCount(player, RebirthConfig.REBIRTH_REWARD_ITEM_ID))
                .append("</font><br><br>");
        htmlBuilder.append("<table width=256 cellpadding=1 cellspacing=2><tr>");

        int column = 0;
        for (Entry<Integer, String> entry : skillDefinitionMap.entrySet()) {
            final String definition = entry.getValue();
            final int skillLevel = getSkillLevel(definition);
            if (skillLevel <= 0) {
                log.warn(
                        "Skipping invalid rebirth skill definition in selection window: playerId={} playerName={}"
                                + " definition={}",
                        player.getObjectId(),
                        player.getName(),
                        definition);
                continue;
            }

            final int skillId = entry.getKey().intValue();
            final Skill skill = SkillData.getInstance().getSkill(skillId, skillLevel);
            if (skill == null) {
                log.warn(
                        "Configured rebirth skill was not found in selection window: playerId={} playerName={}"
                                + " skillId={} skillLevel={} definition={}",
                        player.getObjectId(),
                        player.getName(),
                        skillId,
                        skillLevel,
                        definition);
                continue;
            }

            final int itemCost = getSkillCost(definition);
            if (column == SKILLS_PER_ROW) {
                htmlBuilder.append("</tr><tr>");
                column = 0;
            }

            final String icon = (skillId < SKILL_ICON_PADDING_THRESHOLD) ? ("0" + skillId) : String.valueOf(skillId);
            htmlBuilder.append("<td width=90 align=center>");
            htmlBuilder.append("<img src=\"icon.skill").append(icon).append("\" width=32 height=32><br1>");
            htmlBuilder
                    .append("<font color=\"FFDD99\">")
                    .append(skill.getName())
                    .append("</font><br1>");
            htmlBuilder
                    .append("<font color=\"FFFF99\">Lv. ")
                    .append(skill.getLevel())
                    .append("</font><br1>");
            htmlBuilder.append("<font color=\"99FF99\">Cost: ").append(itemCost).append("</font><br1>");

            if (selectedSkillSet.contains(Integer.valueOf(skillId))) {
                htmlBuilder.append("<font color=AAAAAA>Owned</font>");
            } else if (selectedSkills.size() >= allowedSkills) {
                htmlBuilder.append("<font color=AAAAAA>Limit reached</font>");
            } else {
                htmlBuilder
                        .append("<button value=\"Choose\" action=\"bypass -h rebirth_previewSkill ")
                        .append(skillId)
                        .append("\" width=40 height=20 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\">");
            }

            htmlBuilder.append("</td>");
            column++;
        }

        htmlBuilder.append("</tr></table><br>");
        htmlBuilder.append("<button value=\"Return\" action=\"bypass -h rebirth_openmenu\" width=95 height=20"
                + " back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\">");
        htmlBuilder.append("</center></body></html>");

        html.setHtml(htmlBuilder.toString());
        DialogWindows.show(player, html);
    }

    public void displaySkillPreviewWindow(Player player, int objectId, int skillId) {
        WorldPartition.assertOwner();
        final List<String> skillDefinitions = getSkillPool(player);
        final Map<Integer, String> skillDefinitionMap = createSkillDefinitionMap(skillDefinitions, player);
        final List<Integer> savedSkills = loadValidatedSelectedSkills(player, skillDefinitionMap);
        final Set<Integer> savedSkillSet = createSkillSet(savedSkills);
        final int rebirthCount = getRebirthLevel(player);
        displaySkillPreviewWindow(
                player, objectId, skillId, skillDefinitionMap, savedSkills, savedSkillSet, rebirthCount);
    }

    public void displayMainWindow(Player player, int objectId) {
        WorldPartition.assertOwner();
        final Map<Integer, String> skillDefinitionMap = createSkillDefinitionMap(getSkillPool(player), player);
        final List<Integer> selectedSkills = loadValidatedSelectedSkills(player, skillDefinitionMap);
        final int currentRebirthCount = getRebirthLevel(player);
        displayMainWindow(player, objectId, selectedSkills, currentRebirthCount, skillDefinitionMap);
    }

    public void acquireRebirthSkill(Player player, int objectId, int skillId) {
        WorldPartition.assertOwner();
        final int playerId = player.getObjectId();
        if (!rebirthSkillOperationsInProgress.add(playerId)) {
            player.sendMessage(REBIRTH_BUSY_MESSAGE);
            return;
        }

        try {
            final Map<Integer, String> skillDefinitionMap = createSkillDefinitionMap(getSkillPool(player), player);
            final List<Integer> savedSkills = loadValidatedSelectedSkills(player, skillDefinitionMap);
            final int rebirthCount = getRebirthLevel(player);
            if (rebirthCount <= 0) {
                player.sendMessage("You must perform at least one Rebirth before selecting skills.");
                displayMainWindow(player, objectId, savedSkills, rebirthCount, skillDefinitionMap);
                return;
            }

            final Set<Integer> savedSkillSet = createSkillSet(savedSkills);
            if (savedSkillSet.contains(Integer.valueOf(skillId))) {
                player.sendMessage("You already own this rebirth skill.");
                displayMainWindow(player, objectId, savedSkills, rebirthCount, skillDefinitionMap);
                return;
            }

            final int allowedSkills = Math.min(rebirthCount, RebirthConfig.REBIRTH_MAX_SELECTED_SKILLS);
            if (savedSkills.size() >= allowedSkills) {
                player.sendMessage("You have reached the maximum number of skills allowed. (" + allowedSkills + ").");
                displayMainWindow(player, objectId, savedSkills, rebirthCount, skillDefinitionMap);
                return;
            }

            final String definition = getSkillDefinition(skillDefinitionMap, skillId);
            if (definition == null) {
                player.sendMessage("This skill is not configured for your class.");
                displayMainWindow(player, objectId, savedSkills, rebirthCount, skillDefinitionMap);
                return;
            }

            final int itemCost = getSkillCost(definition);
            if (!consumeItem(
                    player, RebirthConfig.REBIRTH_REWARD_ITEM_ID, itemCost, ItemProcessType.DESTROY, "rebirth token")) {
                displaySkillPreviewWindow(
                        player, objectId, skillId, skillDefinitionMap, savedSkills, savedSkillSet, rebirthCount);
                return;
            }

            savedSkills.add(Integer.valueOf(skillId));
            saveSelectedSkills(player, savedSkills);
            grantRebirthSkills(player, skillDefinitionMap, savedSkills);
            playRebirthSelectFx(player);
            player.sendMessage("Rebirth skill purchased successfully.");
            displayMainWindow(player, objectId, savedSkills, rebirthCount, skillDefinitionMap);
        } finally {
            rebirthSkillOperationsInProgress.remove(playerId);
        }
    }

    public void resetRebirthSkill(Player player, int objectId, int skillId) {
        WorldPartition.assertOwner();
        final int playerId = player.getObjectId();
        if (!rebirthSkillOperationsInProgress.add(playerId)) {
            player.sendMessage(REBIRTH_BUSY_MESSAGE);
            return;
        }

        try {
            final Map<Integer, String> skillDefinitionMap = createSkillDefinitionMap(getSkillPool(player), player);
            final List<Integer> savedSkills = loadValidatedSelectedSkills(player, skillDefinitionMap);
            final Set<Integer> savedSkillSet = createSkillSet(savedSkills);
            final int rebirthCount = getRebirthLevel(player);
            if (!savedSkillSet.contains(Integer.valueOf(skillId))) {
                player.sendMessage("You do not own this rebirth skill.");
                displayMainWindow(player, objectId, savedSkills, rebirthCount, skillDefinitionMap);
                return;
            }

            final String definition = getSkillDefinition(skillDefinitionMap, skillId);
            if (definition == null) {
                player.sendMessage("The configured skill data is invalid.");
                displayMainWindow(player, objectId, savedSkills, rebirthCount, skillDefinitionMap);
                return;
            }

            final int skillLevel = getSkillLevel(definition);
            final int itemCost = getSkillCost(definition);
            final int refundAmount = getRefundAmount(itemCost);

            savedSkills.remove(Integer.valueOf(skillId));
            saveSelectedSkills(player, savedSkills);

            final Skill skill = SkillData.getInstance().getSkill(skillId, skillLevel);
            if (skill != null) {
                player.removeSkill(skill, true);
            } else {
                log.warn(
                        "Configured rebirth skill could not be removed because it was not found: playerId={}"
                                + " playerName={} skillId={} skillLevel={} definition={}",
                        playerId,
                        player.getName(),
                        skillId,
                        skillLevel,
                        definition);
            }
            player.sendSkillList();

            if (refundAmount > 0) {
                player.addItem(
                        ItemProcessType.REFUND, RebirthConfig.REBIRTH_REWARD_ITEM_ID, refundAmount, player, true);
                player.sendMessage("Refunded " + refundAmount + " rebirth token(s).");
            } else {
                player.sendMessage("Skill removed. Refund mode " + RebirthConfig.REBIRTH_SKILL_REFUND_MODE
                        + " returned no tokens.");
            }

            displayMainWindow(player, objectId, savedSkills, rebirthCount, skillDefinitionMap);
        } finally {
            rebirthSkillOperationsInProgress.remove(playerId);
        }
    }

    public void requestRebirth(Player player) {
        WorldPartition.assertOwner();
        final int playerId = player.getObjectId();
        if (!rebirthOperationsInProgress.add(playerId)) {
            player.sendMessage(REBIRTH_BUSY_MESSAGE);
            return;
        }

        try {
            if (!RebirthConfig.REBIRTH_ALLOW_REBIRTH) {
                player.sendMessage("Rebirth is disabled by configuration.");
                return;
            }
            if (player.getLevel() < RebirthConfig.REBIRTH_MIN_LEVEL) {
                player.sendMessage(
                        "You do not meet the minimum level for Rebirth (" + RebirthConfig.REBIRTH_MIN_LEVEL + ").");
                return;
            }
            if (player.isAlikeDead() || player.isCastingNow() || player.isAttackingNow()) {
                player.sendMessage("You cannot request Rebirth right now.");
                return;
            }

            final int currentRebirthCount = getRebirthLevel(player);
            if (currentRebirthCount >= RebirthConfig.REBIRTH_MAX_COUNT) {
                player.sendMessage("You are currently at your maximum rebirth count.");
                return;
            }

            if (!consumeItem(
                    player,
                    RebirthConfig.REBIRTH_ITEM_ID,
                    RebirthConfig.REBIRTH_ITEM_AMOUNT,
                    ItemProcessType.DESTROY,
                    "rebirth request")) {
                return;
            }

            grantRebirth(player, currentRebirthCount + 1);
        } finally {
            rebirthOperationsInProgress.remove(playerId);
        }
    }

    private void grantRebirth(Player player, int newCount) {
        final int playerId = player.getObjectId();
        final String playerName = player.getName();
        player.setRebirthCount(newCount);

        try {
            final long currentExp = player.getExp();
            final long targetExp = ExperienceData.getInstance().getExpForLevel(1);
            if (currentExp > targetExp) {
                player.getStat().setLevel((byte) 1);
                player.removeExpAndSp(currentExp - targetExp, 0);
                player.setCurrentHpMp(player.getMaxHp(), player.getMaxMp());
                player.setCurrentCp(player.getMaxCp());
                player.broadcastUserInfo();
            }

            player.setPlayerClass(player.getBaseClass());
            if (RebirthConfig.REBIRTH_DELETE_ALL_SKILLS) {
                for (Skill skill : player.getAllSkills()) {
                    if (skill == null) {
                        continue;
                    }
                    if (RebirthConfig.REBIRTH_SKILL_DELETE_WHITELIST.contains(Integer.valueOf(skill.getId()))) {
                        continue;
                    }
                    if (isProtectedByGroup(player, skill)) {
                        continue;
                    }
                    player.removeSkill(skill, true);
                }
            }
            player.giveAvailableSkills(true, true, true);
            if (RebirthConfig.REBIRTH_DELETE_RESTORE_TEMPORARY_SKILLS) {
                player.regiveTemporarySkills();
            }
        } catch (Exception e) {
            log.error(
                    "Failed during critical rebirth section: playerId={} playerName={} newCount={}",
                    playerId,
                    playerName,
                    newCount,
                    e);
            player.sendMessage("Rebirth could not be completed due to an internal error.");
            return;
        }

        try {
            final Map<Integer, String> skillDefinitionMap = createSkillDefinitionMap(getSkillPool(player), player);
            final List<Integer> selectedSkills = loadValidatedSelectedSkills(player, skillDefinitionMap);
            grantRewardTokens(player);
            if (!RebirthConfig.REBIRTH_DELETE_RESTORE_TEMPORARY_SKILLS) {
                grantRebirthSkills(player, skillDefinitionMap, selectedSkills);
            }
            player.sendSkillList();
            player.broadcastUserInfo();
            player.broadcastStatusUpdate();
            displayCongrats(player, newCount);
            player.sendMessage("Rebirth applied successfully. You have been reborn!");
            routePostRebirthUi(player, selectedSkills, newCount, skillDefinitionMap);
        } catch (Exception e) {
            log.error(
                    "Failed during post-commit rebirth section: playerId={} playerName={} newCount={}",
                    playerId,
                    playerName,
                    newCount,
                    e);
        }
    }

    /** Matches the tree key whatever its numeric type. */
    private boolean isSkillInTree(Skill skill, Map<?, ?> tree) {
        if ((skill == null) || (tree == null) || tree.isEmpty()) {
            return false;
        }

        final long skillHashCode = SkillData.getSkillHashCode(skill.getId(), skill.getLevel());
        return tree.containsKey(Integer.valueOf((int) skillHashCode)) || tree.containsKey(Long.valueOf(skillHashCode));
    }

    private int getRootClassId(int classId) {
        if (rootClassIds.containsKey(classId)) {
            return rootClassIds.get(classId);
        }

        final PlayerClass playerClass = PlayerClass.getPlayerClass(classId);
        if (playerClass != null) {
            return playerClass.getRootClass().getId();
        }
        return classId;
    }

    private Int2IntMap loadRootClassIds() {
        final File file = new File(CLASS_LIST_FILE);
        if (!file.exists()) {
            log.warn("Rebirth class list file not found: {}", CLASS_LIST_FILE);
            return Int2IntMaps.EMPTY_MAP;
        }

        final Int2IntMap loaded = new Int2IntLinkedOpenHashMap();

        final Map<Integer, Integer> parentClassIds = new HashMap<>();
        try {
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            final NodeList classNodes = factory.newDocumentBuilder().parse(file).getElementsByTagName("class");
            for (int i = 0; i < classNodes.getLength(); i++) {
                final Node classNode = classNodes.item(i);
                final int classId = parseIntAttribute(classNode, "classId", -1);
                if (classId < 0) {
                    continue;
                }

                parentClassIds.put(
                        Integer.valueOf(classId), Integer.valueOf(parseIntAttribute(classNode, "parentClassId", -1)));
            }

            for (Integer classId : parentClassIds.keySet()) {
                loaded.put(classId.intValue(), resolveRootClassId(classId.intValue(), parentClassIds));
            }
        } catch (Exception e) {
            log.warn("Failed to parse rebirth class list file: {}", CLASS_LIST_FILE, e);
        }

        return Int2IntMaps.unmodifiable(loaded);
    }

    private int resolveRootClassId(int classId, Map<Integer, Integer> parentClassIds) {
        int currentClassId = classId;
        final Set<Integer> visited = new HashSet<>();
        while (visited.add(Integer.valueOf(currentClassId))) {
            final Integer parentClassId = parentClassIds.get(Integer.valueOf(currentClassId));
            if ((parentClassId == null) || (parentClassId.intValue() < 0)) {
                return currentClassId;
            }
            currentClassId = parentClassId.intValue();
        }
        return classId;
    }

    private int parseIntAttribute(Node node, String attributeName, int defaultValue) {
        if ((node == null)
                || (node.getAttributes() == null)
                || (node.getAttributes().getNamedItem(attributeName) == null)) {
            return defaultValue;
        }

        try {
            return Integer.parseInt(
                    node.getAttributes().getNamedItem(attributeName).getNodeValue());
        } catch (NumberFormatException e) {
            log.warn(
                    "Failed to parse rebirth class attribute: attribute={} value={}",
                    attributeName,
                    node.getAttributes().getNamedItem(attributeName).getNodeValue(),
                    e);
            return defaultValue;
        }
    }

    private void grantRewardTokens(Player player) {
        if ((RebirthConfig.REBIRTH_REWARD_ITEM_ID <= 0) || (RebirthConfig.REBIRTH_REWARD_ITEM_AMOUNT <= 0)) {
            return;
        }

        player.addItem(
                ItemProcessType.REWARD,
                RebirthConfig.REBIRTH_REWARD_ITEM_ID,
                RebirthConfig.REBIRTH_REWARD_ITEM_AMOUNT,
                player,
                true);
        player.sendMessage("You received " + RebirthConfig.REBIRTH_REWARD_ITEM_AMOUNT + " rebirth token(s).");
    }

    private void displayCongrats(Player player, int rebirthCount) {
        if (RebirthConfig.REBIRTH_FINISH_SOCIAL_ID > 0) {
            player.broadcastPacket(new SocialAction(player.getObjectId(), RebirthConfig.REBIRTH_FINISH_SOCIAL_ID));
        }
        if (RebirthConfig.REBIRTH_FINISH_EFFECT_SKILL_ID > 0) {
            player.broadcastPacket(new MagicSkillUse(
                    player,
                    player,
                    RebirthConfig.REBIRTH_FINISH_EFFECT_SKILL_ID,
                    RebirthConfig.REBIRTH_FINISH_EFFECT_SKILL_LVL,
                    1,
                    0));
        }

        final String screenMessage = RebirthConfig.REBIRTH_SCREEN_MESSAGE
                .replace("%player%", player.getName())
                .replace("%rebirth_count%", String.valueOf(rebirthCount))
                .replace("%max_rebirth%", String.valueOf(RebirthConfig.REBIRTH_MAX_COUNT));
        final String globalAnnouncement = RebirthConfig.REBIRTH_GLOBAL_ANNOUNCEMENT
                .replace("%player%", player.getName())
                .replace("%rebirth_count%", String.valueOf(rebirthCount))
                .replace("%max_rebirth%", String.valueOf(RebirthConfig.REBIRTH_MAX_COUNT));

        if (RebirthConfig.REBIRTH_SCREEN_MESSAGE_ENABLED) {
            player.sendPacket(new ExShowScreenMessage(
                    screenMessage,
                    getScreenMessagePosition(RebirthConfig.REBIRTH_SCREEN_MESSAGE_POSITION),
                    RebirthConfig.REBIRTH_SCREEN_MESSAGE_TIME));
        }
        if (RebirthConfig.REBIRTH_GLOBAL_ANNOUNCEMENT_ENABLED) {
            World.broadcastToAllOnlinePlayers(globalAnnouncement, RebirthConfig.REBIRTH_GLOBAL_ANNOUNCEMENT_CRITICAL);
        }

        player.sendMessage("Congratulations " + player.getName() + "! You have been Reborn!");
    }

    private void routePostRebirthUi(
            Player player, List<Integer> selectedSkills, int rebirthCount, Map<Integer, String> skillDefinitionMap) {
        displayMainWindow(player, 0, selectedSkills, rebirthCount, skillDefinitionMap);
        player.sendMessage("Use your rebirth tokens to purchase skills.");
    }

    public void playRebirthSelectFx(Player player) {
        WorldPartition.assertOwner();
        if (RebirthConfig.REBIRTH_SELECT_SOCIAL_ID > 0) {
            player.broadcastPacket(new SocialAction(player.getObjectId(), RebirthConfig.REBIRTH_SELECT_SOCIAL_ID));
        }
        if (RebirthConfig.REBIRTH_SELECT_EFFECT_SKILL_ID > 0) {
            player.broadcastPacket(new MagicSkillUse(
                    player,
                    player,
                    RebirthConfig.REBIRTH_SELECT_EFFECT_SKILL_ID,
                    RebirthConfig.REBIRTH_SELECT_EFFECT_SKILL_LVL,
                    1,
                    0));
        }
    }

    private boolean consumeItem(Player player, int itemId, long amount, ItemProcessType processType, String reason) {
        if ((player == null) || (itemId <= 0) || (amount <= 0) || (amount > Integer.MAX_VALUE)) {
            log.warn(
                    "Invalid consumeItem request: player={} itemId={} amount={} processType={} reason={}",
                    player,
                    itemId,
                    amount,
                    processType,
                    reason);
            return false;
        }

        final Item item = player.getInventory().getItemByItemId(itemId);
        if ((item == null) || (item.getCount() < amount)) {
            final String itemName = ((item != null) && (item.getTemplate() != null))
                    ? item.getTemplate().getName()
                    : ("Item " + itemId);
            player.sendMessage("You need at least " + amount + " [ " + itemName + " ] for " + reason + ".");
            return false;
        }

        return player.getInventory().destroyItem(processType, item, amount, player, null) != null;
    }

    public void grantRebirthSkills(Player player) {
        WorldPartition.assertOwner();
        grantRebirthSkills(player, getSelectedSkills(player));
    }

    public void grantRebirthSkills(Player player, List<Integer> storedSkillIds) {
        WorldPartition.assertOwner();
        final Map<Integer, String> skillDefinitionMap = createSkillDefinitionMap(getSkillPool(player), player);
        grantRebirthSkills(
                player, skillDefinitionMap, validatedSelectedSkills(player, skillDefinitionMap, storedSkillIds));
    }

    private void grantRebirthSkills(
            Player player, Map<Integer, String> skillDefinitionMap, List<Integer> selectedSkills) {
        if (!RebirthConfig.REBIRTH_INHERIT_SKILLS_TO_SUBCLASSES && (player.getClassIndex() > 0)) {
            return;
        }

        for (int skillId : selectedSkills) {
            final String definition = getSkillDefinition(skillDefinitionMap, skillId);
            if (definition == null) {
                log.warn(
                        "Skipping selected rebirth skill because definition was not found: playerId={} playerName={}"
                                + " skillId={}",
                        player.getObjectId(),
                        player.getName(),
                        skillId);
                continue;
            }

            final Skill skill = SkillData.getInstance().getSkill(skillId, getSkillLevel(definition));
            if (skill != null) {
                player.addSkill(skill, true);
            } else {
                log.warn(
                        "Skipping selected rebirth skill because skill data was not found: playerId={} playerName={}"
                                + " skillId={} definition={}",
                        player.getObjectId(),
                        player.getName(),
                        skillId,
                        definition);
            }
        }
        player.sendSkillList();
    }

    public int getRebirthLevel(Player player) {
        WorldPartition.assertOwner();
        return player.getRebirthCount();
    }

    public List<Integer> getSelectedSkills(Player player) {
        WorldPartition.assertOwner();
        return new ArrayList<>(player.getRebirthSkillIds());
    }

    public void saveSelectedSkills(Player player, List<Integer> skills) {
        WorldPartition.assertOwner();
        player.setRebirthSkillIds(skills);
    }

    private void displaySkillPreviewWindow(
            Player player,
            int objectId,
            int skillId,
            Map<Integer, String> skillDefinitionMap,
            List<Integer> savedSkills,
            Set<Integer> savedSkillSet,
            int rebirthCount) {
        final String definition = getSkillDefinition(skillDefinitionMap, skillId);
        if (definition == null) {
            player.sendMessage("Invalid skill.");
            return;
        }

        final int targetLevel = getSkillLevel(definition);
        final Skill skill = SkillData.getInstance().getSkill(skillId, targetLevel);
        if (skill == null) {
            log.warn(
                    "Configured rebirth skill preview was not found: playerId={} playerName={} skillId={}"
                            + " targetLevel={} definition={}",
                    player.getObjectId(),
                    player.getName(),
                    skillId,
                    targetLevel,
                    definition);
            player.sendMessage("Invalid skill.");
            return;
        }

        final int itemCost = getSkillCost(definition);
        final int allowedSkills = Math.min(rebirthCount, RebirthConfig.REBIRTH_MAX_SELECTED_SKILLS);
        final long availableTokens = getItemCount(player, RebirthConfig.REBIRTH_REWARD_ITEM_ID);
        final boolean alreadySelected = savedSkillSet.contains(Integer.valueOf(skillId));
        final boolean limitReached = savedSkills.size() >= allowedSkills;
        final boolean hasEnoughTokens = availableTokens >= itemCost;

        final HtmlDialog html = new HtmlDialog(objectId);
        final StringBuilder htmlBuilder = new StringBuilder();

        htmlBuilder.append("<html><body><center>");
        htmlBuilder.append("<br>");
        htmlBuilder.append("<font color=\"LEVEL\">Rebirth Manager</font><br>");
        htmlBuilder.append("<table width=256 border=0 cellpadding=1 cellspacing=2>");
        htmlBuilder.append("<tr><td width=95 align=center>");
        htmlBuilder.append("<font color=\"66CC66\">Your Rebirths</font><br1>");
        htmlBuilder
                .append("<font color=\"FFFF99\">")
                .append(rebirthCount)
                .append('/')
                .append(RebirthConfig.REBIRTH_MAX_COUNT)
                .append("</font><br1>");
        htmlBuilder
                .append("<font color=\"99FF99\">Tokens: ")
                .append(availableTokens)
                .append("</font>");
        htmlBuilder.append("</td><td width=95 align=center>");
        final String icon = (skillId < SKILL_ICON_PADDING_THRESHOLD) ? ("0" + skillId) : String.valueOf(skillId);
        htmlBuilder.append("<img src=\"icon.skill").append(icon).append("\" width=32 height=32><br1>");
        htmlBuilder.append("<font color=\"FFDD99\">").append(skill.getName()).append("</font><br1>");
        htmlBuilder
                .append("<font color=\"FFFF99\">Lv. ")
                .append(skill.getLevel())
                .append("</font><br1>");
        htmlBuilder.append("<font color=\"99FF99\">Cost: ").append(itemCost).append("</font>");
        htmlBuilder.append("</td></tr></table>");
        htmlBuilder.append("<br1>");
        htmlBuilder
                .append("<font color=\"LEVEL\">This purchase consumes ")
                .append(itemCost)
                .append(" token(s).</font><br1>");
        htmlBuilder
                .append("<font color=\"LEVEL\">Refund: ")
                .append(RebirthConfig.REBIRTH_SKILL_REFUND_MODE)
                .append("</font><br1>");
        htmlBuilder.append("<font color=\"66CC66\">Rebirth Skills Obtained</font><br1>");
        htmlBuilder.append(buildAcquiredSkillsHtml(player, savedSkills, skillDefinitionMap, false));
        htmlBuilder.append("<br1>");
        if (!alreadySelected && !limitReached && hasEnoughTokens) {
            htmlBuilder
                    .append("<button value=\"Confirm\" action=\"bypass -h rebirth_confirmSkill ")
                    .append(skillId)
                    .append("\" width=95 height=20 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\"><br1>");
        } else {
            if (alreadySelected) {
                htmlBuilder.append("<font color=AAAAAA>Already selected.</font><br1>");
            }
            if (limitReached) {
                htmlBuilder.append("<font color=AAAAAA>Skill limit reached.</font><br1>");
            }
            if (!hasEnoughTokens) {
                htmlBuilder.append("<font color=FF6666>Not enough tokens.</font><br1>");
            }
        }

        htmlBuilder.append("<button value=\"Return\" action=\"bypass -h rebirth_selectskills\" width=95 height=20"
                + " back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\">");
        htmlBuilder.append("</center></body></html>");

        html.setHtml(htmlBuilder.toString());
        DialogWindows.show(player, html);
    }

    private void displayMainWindow(
            Player player,
            int objectId,
            List<Integer> selectedSkills,
            int rebirthCount,
            Map<Integer, String> skillDefinitionMap) {
        final long tokenCount = getItemCount(player, RebirthConfig.REBIRTH_REWARD_ITEM_ID);

        final HtmlDialog html = new HtmlDialog(objectId);
        html.setFile(player, "data/html/default/70001_dynamic.htm");
        html.replace("%rebirth_count%", rebirthCount + "/" + RebirthConfig.REBIRTH_MAX_COUNT);
        html.replace("%rebirth_icons%", buildAcquiredSkillsHtml(player, selectedSkills, skillDefinitionMap, true));
        html.replace("%next_skill_icon%", "<img src=\"icon.etc_coins_gold_i00\" width=32 height=32>");
        html.replace("%next_skill_name%", "Rebirth Tokens");
        html.replace("%next_skill_lvl%", String.valueOf(tokenCount));
        html.replace("%next_skill_desc%", "Refund mode: " + RebirthConfig.REBIRTH_SKILL_REFUND_MODE);

        if (rebirthCount < RebirthConfig.REBIRTH_MAX_COUNT) {
            html.replace(
                    "%rebirth_button%",
                    "<button value=\"Request Rebirth\" action=\"bypass -h rebirth_confirmrequest\" width=130 height=20"
                            + " back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\">");
        } else {
            html.replace("%rebirth_button%", "<font color=AAAAAA>Max Rebirth reached.</font>");
        }

        DialogWindows.show(player, html);
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static RebirthManager getInstance() {
        WorldPartition.assertOwner();
        final RebirthManager current = instance;
        if (current == null) {
            throw new IllegalStateException("RebirthManager is used before the Spring context created it.");
        }
        return current;
    }
}
