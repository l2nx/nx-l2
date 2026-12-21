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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.ConfigLoader;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.sql.CrestTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.data.xml.ArmorSetData;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.data.xml.CategoryData;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.data.xml.CubicData;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.DynamicExpRateData;
import app.l2nx.highfive.data.xml.ElementalAttributeData;
import app.l2nx.highfive.data.xml.EnchantItemData;
import app.l2nx.highfive.data.xml.EnchantItemGroupsData;
import app.l2nx.highfive.data.xml.EnchantItemHPBonusData;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.EnchantSkillGroupsData;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.ExperienceLossData;
import app.l2nx.highfive.data.xml.FenceData;
import app.l2nx.highfive.data.xml.FishData;
import app.l2nx.highfive.data.xml.FishingMonstersData;
import app.l2nx.highfive.data.xml.FishingRodsData;
import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.data.xml.HitConditionBonusData;
import app.l2nx.highfive.data.xml.InitialEquipmentData;
import app.l2nx.highfive.data.xml.InitialShortcutData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.KarmaLossData;
import app.l2nx.highfive.data.xml.LevelUpCrystalData;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.NpcNameLocalisationData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.PetSkillData;
import app.l2nx.highfive.data.xml.PlayerTemplateData;
import app.l2nx.highfive.data.xml.PrimeShopData;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.data.xml.SecondaryAuthData;
import app.l2nx.highfive.data.xml.SendMessageLocalisationData;
import app.l2nx.highfive.data.xml.SiegeScheduleData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillLearnData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.data.xml.SpawnData;
import app.l2nx.highfive.data.xml.StaticObjectData;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.FakePlayerChatManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.network.NpcStringId;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.NpcHtmlMessage;
import app.l2nx.highfive.scripting.ScriptEngine;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

/**
 * @author NosBit, Mobius
 */
@Slf4j
public class AdminReload implements IAdminCommandHandler {

    private static final String[] ADMIN_COMMANDS = {"admin_reload", "admin_reload_menu", "admin_reload_menu_page"};

    private static final String RELOAD_USAGE = "Usage: //reload <type> [parameters]";

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final StringTokenizer st = new StringTokenizer(command, " ");
        final String actualCommand = st.nextToken();
        if (actualCommand.equalsIgnoreCase("admin_reload_menu")) {
            showReloadMenu(activeChar, 0);
            return true;
        }

        if (actualCommand.equalsIgnoreCase("admin_reload_menu_page")) {
            final int page = st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : 0;
            showReloadMenu(activeChar, page);
            return true;
        }

        // confirmDlg="true" is set for admin_reload in admincommands.xml.
        if (actualCommand.equalsIgnoreCase("admin_reload")) {
            if (!st.hasMoreTokens()) {
                showReloadMenu(activeChar, 0);
                return true;
            }

            final String type = st.nextToken();
            switch (type.toLowerCase()) {
                case "access": {
                    AdminData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Access.");
                    break;
                }
                case "buylist": {
                    BuyListData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Buylists.");
                    break;
                }
                case "category": {
                    CategoryData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Category data.");
                    break;
                }
                case "classlist": {
                    ClassListData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Class List data.");
                    break;
                }
                case "config": {
                    ConfigLoader.reload();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Configs.");
                    break;
                }
                case "crest": {
                    final String gm = activeChar.getName();
                    CrestTable.getInstance()
                            .reload(() -> GmListTable.getInstance().broadcastMessageToGMs(gm + ": Reloaded Crests."));
                    break;
                }
                case "cubic": {
                    CubicData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Cubic data.");
                    break;
                }
                case "cw": {
                    CursedWeaponsManager.getInstance().reload();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Cursed Weapons.");
                    break;
                }
                case "door": {
                    DoorData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Doors.");
                    break;
                }
                case "dynamicexprate": {
                    DynamicExpRateData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Dynamic Exp Rate data.");
                    break;
                }
                case "effect": {
                    try {
                        ScriptEngine.getInstance().executeScript(ScriptEngine.EFFECT_MASTER_HANDLER);
                        GmListTable.getInstance()
                                .broadcastMessageToGMs(activeChar.getName() + ": Reloaded effect master handler.");
                    } catch (Exception e) {
                        log.warn("Failed executing effect master handler!", e);
                        activeChar.sendSysMessage("Error reloading effect master handler!");
                    }
                    break;
                }
                case "elementalattribute": {
                    ElementalAttributeData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Elemental Attribute data.");
                    break;
                }
                case "enchant": {
                    EnchantItemOptionsData.getInstance().load();
                    EnchantItemGroupsData.getInstance().load();
                    EnchantItemData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded item enchanting data.");
                    break;
                }
                case "enchantitemhpbonus": {
                    EnchantItemHPBonusData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Enchant Item HPBonus data.");
                    break;
                }
                case "enchantskillgroups": {
                    EnchantSkillGroupsData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Enchant Skill Groups data.");
                    break;
                }
                case "experience": {
                    ExperienceData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Experience data.");
                    break;
                }
                case "experienceloss": {
                    ExperienceLossData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Experience Loss data.");
                    break;
                }
                case "fakeplayerchat": {
                    FakePlayerChatManager.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Fake Player Chat data.");
                    break;
                }
                case "fence": {
                    FenceData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Fence data.");
                    break;
                }
                case "fish": {
                    FishData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Fish data.");
                    break;
                }
                case "fishingmonsters": {
                    FishingMonstersData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Fishing Monsters data.");
                    break;
                }
                case "fishingrods": {
                    FishingRodsData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Fishing Rods data.");
                    break;
                }
                case "handler": {
                    try {
                        ScriptEngine.getInstance().executeScript(ScriptEngine.MASTER_HANDLER);
                        GmListTable.getInstance()
                                .broadcastMessageToGMs(activeChar.getName() + ": Reloaded master handler.");
                    } catch (Exception e) {
                        log.warn("Failed executing master handler!", e);
                        activeChar.sendSysMessage("Error reloading master handler!");
                    }
                    break;
                }
                case "henna": {
                    HennaData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Henna data.");
                    break;
                }
                case "hitconditionbonus": {
                    HitConditionBonusData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Hit Condition Bonus data.");
                    break;
                }
                case "htm":
                case "html": {
                    if (st.hasMoreElements()) {
                        final String path = st.nextToken();
                        final File file = new File(ServerConfig.DATAPACK_ROOT, "data/html/" + path);
                        if (file.exists()) {
                            HtmCache.getInstance().reload(file);
                            GmListTable.getInstance()
                                    .broadcastMessageToGMs(
                                            activeChar.getName() + ": Reloaded Htm File:" + file.getName() + ".");
                        } else {
                            activeChar.sendSysMessage("File or Directory does not exist.");
                        }
                    } else {
                        HtmCache.getInstance().reload();
                        activeChar.sendSysMessage(
                                "Cache[HTML]: " + HtmCache.getInstance().getMemoryUsage() + " megabytes on "
                                        + HtmCache.getInstance().getLoadedFiles() + " files loaded");
                        GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Htms.");
                    }
                    break;
                }
                case "initialequipment": {
                    InitialEquipmentData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Initial Equipment data.");
                    break;
                }
                case "initialshortcut": {
                    InitialShortcutData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Initial Shortcut data.");
                    break;
                }
                case "instance": {
                    InstanceManager.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Instances data.");
                    break;
                }
                case "item": {
                    ItemData.getInstance().reload();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Items.");
                    break;
                }
                case "itemmall":
                case "primeshop": {
                    PrimeShopData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded item mall data.");
                    break;
                }
                case "karmaloss": {
                    KarmaLossData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Karma Loss data.");
                    break;
                }
                case "levelupcrystal": {
                    LevelUpCrystalData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Level Up Crystal data.");
                    break;
                }
                case "localisations": {
                    SystemMessageId.loadLocalisations();
                    NpcStringId.loadLocalisations();
                    SendMessageLocalisationData.getInstance().load();
                    NpcNameLocalisationData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Localisation data.");
                    break;
                }
                case "mapregion": {
                    MapRegionData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Map Region data.");
                    break;
                }
                case "multisell": {
                    MultisellData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Multisells.");
                    break;
                }
                case "npc": {
                    NpcData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Npcs.");
                    break;
                }
                case "options": {
                    OptionData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Options data.");
                    break;
                }
                case "petdata": {
                    PetDataTable.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Pet Data data.");
                    break;
                }
                case "petskill": {
                    PetSkillData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Pet Skill data.");
                    break;
                }
                case "playertemplate": {
                    PlayerTemplateData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Player Template data.");
                    break;
                }
                case "quest": {
                    if (st.hasMoreElements()) {
                        final String value = st.nextToken();
                        if (!StringUtils.isNumeric(value)) {
                            ScriptManager.getInstance().reload(value);
                            GmListTable.getInstance()
                                    .broadcastMessageToGMs(
                                            activeChar.getName() + ": Reloaded Quest Name:" + value + ".");
                        } else {
                            final int questId = Integer.parseInt(value);
                            ScriptManager.getInstance().reload(questId);
                            GmListTable.getInstance()
                                    .broadcastMessageToGMs(
                                            activeChar.getName() + ": Reloaded Quest ID:" + questId + ".");
                        }
                    } else {
                        ScriptManager.getInstance().reloadAllScripts();
                        activeChar.sendSysMessage("All scripts have been reloaded.");
                        GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Quests.");
                    }
                    break;
                }
                case "recipe": {
                    RecipeData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Recipe data.");
                    break;
                }
                case "secondaryauth": {
                    SecondaryAuthData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Secondary Auth data.");
                    break;
                }
                case "sets": {
                    ArmorSetData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Armor sets data.");
                    break;
                }
                case "siegeschedule": {
                    SiegeScheduleData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Siege Schedule data.");
                    break;
                }
                case "skill": {
                    SkillData.getInstance().reload();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Skills.");
                    break;
                }
                case "skilllearn": {
                    SkillLearnData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Skill Learn data.");
                    break;
                }
                case "skilltree": {
                    SkillTreeData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Skill Tree data.");
                    break;
                }
                case "spawn": {
                    SpawnData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Spawn data.");
                    break;
                }
                case "staticobject": {
                    StaticObjectData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Static Object data.");
                    break;
                }
                case "teleport": {
                    TeleporterData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Teleports.");
                    break;
                }
                case "transform": {
                    TransformData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded transform data.");
                    break;
                }
                case "walker": {
                    WalkingManager.getInstance().load();
                    activeChar.sendSysMessage("All walkers have been reloaded");
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Walkers.");
                    break;
                }
                case "zone": {
                    ZoneManager.getInstance().reload();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Zones.");
                    break;
                }
                default: {
                    activeChar.sendMessage(RELOAD_USAGE);
                    return true;
                }
            }

            activeChar.sendSysMessage(
                    "WARNING: There are several known issues regarding this feature. Reloading server data during"
                            + " runtime is STRONGLY NOT RECOMMENDED for live servers, just for developing environments.");
        }

        return true;
    }

    private static final int ITEMS_PER_PAGE = 16; // 2 cols x 8 rows.

    // @formatter:off
    private static final List<String[]> RELOAD_COMMANDS = Arrays.asList(
            new String[] {"Access", "admin_reload access"},
            new String[] {"Armor Sets", "admin_reload sets"},
            new String[] {"BuyList", "admin_reload buylist"},
            new String[] {"Category", "admin_reload category"},
            new String[] {"Class List", "admin_reload classlist"},
            new String[] {"Config", "admin_reload config"},
            new String[] {"Crests", "admin_reload crest"},
            new String[] {"Cubic", "admin_reload cubic"},
            new String[] {"Cursed Weapons", "admin_reload cw"},
            new String[] {"Doors", "admin_reload door"},
            new String[] {"Dynamic Exp Rate", "admin_reload dynamicexprate"},
            new String[] {"Effects", "admin_reload effect"},
            new String[] {"Elem. Attribute", "admin_reload elementalattribute"},
            new String[] {"Ench Item HP Bonus", "admin_reload enchantitemhpbonus"},
            new String[] {"Ench Skill Groups", "admin_reload enchantskillgroups"},
            new String[] {"Enchant", "admin_reload enchant"},
            new String[] {"Experience", "admin_reload experience"},
            new String[] {"Experience Loss", "admin_reload experienceloss"},
            new String[] {"Fake Player Chat", "admin_reload fakeplayerchat"},
            new String[] {"Fence", "admin_reload fence"},
            new String[] {"Fish", "admin_reload fish"},
            new String[] {"Fishing Monsters", "admin_reload fishingmonsters"},
            new String[] {"Fishing Rods", "admin_reload fishingrods"},
            new String[] {"Handler", "admin_reload handler"},
            new String[] {"Henna", "admin_reload henna"},
            new String[] {"Hit Condition Bonus", "admin_reload hitconditionbonus"},
            new String[] {"HTM (path/x.htm)", "admin_reload htm $value"},
            new String[] {"HTML (path/x.htm)", "admin_reload html $value"},
            new String[] {"Initial Equipment", "admin_reload initialequipment"},
            new String[] {"Initial Shortcut", "admin_reload initialshortcut"},
            new String[] {"Instance", "admin_reload instance"},
            new String[] {"Item", "admin_reload item"},
            new String[] {"Item Mall", "admin_reload itemmall"},
            new String[] {"Karma Loss", "admin_reload karmaloss"},
            new String[] {"L2Store", "admin_reload primeshop"},
            new String[] {"LevelUp Crystal", "admin_reload levelupcrystal"},
            new String[] {"Localisations", "admin_reload localisations"},
            new String[] {"Map Region", "admin_reload mapregion"},
            new String[] {"Multisell", "admin_reload multisell"},
            new String[] {"NPC", "admin_reload npc $value"},
            new String[] {"Options", "admin_reload options"},
            new String[] {"Pet Data", "admin_reload petdata"},
            new String[] {"Pet Skill", "admin_reload petskill"},
            new String[] {"Player Template", "admin_reload playertemplate"},
            new String[] {"Quest", "admin_reload quest $value"},
            new String[] {"Recipe", "admin_reload recipe"},
            new String[] {"Secondary Auth", "admin_reload secondaryauth"},
            new String[] {"Siege Schedule", "admin_reload siegeschedule"},
            new String[] {"Skill", "admin_reload skill"},
            new String[] {"Skill Learn", "admin_reload skilllearn"},
            new String[] {"Skill Tree", "admin_reload skilltree"},
            new String[] {"Spawn", "admin_reload spawn"},
            new String[] {"Static Objects", "admin_reload staticobject"},
            new String[] {"Teleport", "admin_reload teleport"},
            new String[] {"Transform", "admin_reload transform"},
            new String[] {"Walker", "admin_reload walker"},
            new String[] {"Zone", "admin_reload zone"});
    // @formatter:on

    private void showReloadMenu(Player activeChar, int page) {
        String content = HtmCache.getInstance().getHtm(activeChar, "data/html/admin/reload.htm");
        final String buttons = generateReloadButtons(page);
        content = content.replace("%buttons%", buttons);
        activeChar.sendPacket(new NpcHtmlMessage(0, 1, content));
    }

    private String generateReloadButtons(int page) {
        final int total = RELOAD_COMMANDS.size();
        final int totalPages = (int) Math.ceil((double) total / ITEMS_PER_PAGE);
        final int start = page * ITEMS_PER_PAGE;
        final int end = Math.min(start + ITEMS_PER_PAGE, total);

        final StringBuilder html = new StringBuilder();

        html.append("<table width=260 cellspacing=0 cellpadding=0><tr>");
        html.append("<td fixwidth=50>Value:</td>");
        html.append("<td fixwidth=150 height=25><edit var=\"value\" width=148></td>");
        html.append("</tr></table><br>");

        html.append("<table width=260>");
        for (int i = start; i < end; i += 2) {
            html.append("<tr>");
            for (int j = i; j < Math.min(i + 2, end); j++) {
                final String[] cmd = RELOAD_COMMANDS.get(j);
                html.append("<td><button value=\"").append(cmd[0]).append("\" ");
                html.append("action=\"bypass ").append(cmd[1]).append("\" ");
                html.append("width=125 height=22 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\"></td>");
            }
            if ((((end - start) % 2) != 0) && ((i + 2) > end)) {
                html.append("<td></td>");
            }
            html.append("</tr>");
        }
        html.append("</table>");

        if (totalPages > 1) {
            html.append("<table width=260><tr>");

            html.append("<td width=80 align=center>");
            if (page > 0) {
                html.append("<button value=\"◄ Prev\" action=\"bypass -h admin_reload_menu_page ")
                        .append(page - 1);
                html.append("\" width=75 height=21 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\">");
            } else {
                html.append("<button value=\"◄ Prev\" action=\"\" width=75 height=21 back=\"L2UI_CT1.Button_DF_Down\""
                        + " fore=\"L2UI_CT1.Button_DF\">");
            }
            html.append("</td>");

            html.append("<td width=100 align=center><font color=\"LEVEL\">Page ")
                    .append(page + 1)
                    .append(" / ")
                    .append(totalPages)
                    .append("</font></td>");

            html.append("<td width=80 align=center>");
            if (page < (totalPages - 1)) {
                html.append("<button value=\"Next ►\" action=\"bypass -h admin_reload_menu_page ")
                        .append(page + 1);
                html.append("\" width=75 height=21 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\">");
            } else {
                html.append("<button value=\"Next ►\" action=\"\" width=75 height=21 back=\"L2UI_CT1.Button_DF_Down\""
                        + " fore=\"L2UI_CT1.Button_DF\">");
            }
            html.append("</td>");

            html.append("</tr></table>");
        }

        return html.toString();
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
