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
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.autoplay.AutoPlayChoices;
import app.l2nx.highfive.autoplay.AutoPlayers;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.data.xml.PetSkillData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.Premiums;
import app.l2nx.highfive.mechanics.events.Containers;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogin;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.options.OptionSkillHolder;
import app.l2nx.highfive.mechanics.options.Options;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.taskmanagers.AutoPlayTaskManager;
import app.l2nx.highfive.taskmanagers.AutoUseTaskManager;
import app.l2nx.highfive.util.HtmlUtil;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import org.apache.commons.lang3.StringUtils;

/**
 * @author Mobius
 */
public class AutoPlay implements IVoicedCommandHandler {
    private static final int PAGE_LIMIT = 7;
    private static final Integer AUTO_ATTACK_ACTION = 2;

    private static final String[] VOICED_COMMANDS = {"play", "playskills", "playitems", "playpotion"};

    private static final Consumer<OnPlayerLogin> ON_PLAYER_LOGIN = event -> {
        if (!GameSettings.AUTO_HUNT.get().enabled()) {
            return;
        }

        final Player player = event.player();
        if (GameSettings.AUTO_HUNT.get().greeting() != null) {
            ChatService.notice(
                    player,
                    ChatType.ANNOUNCEMENT,
                    "AutoPlay",
                    GameSettings.AUTO_HUNT.get().greeting());
        }
    };

    public AutoPlay() {
        Containers.Players()
                .addListener(new ConsumerEventListener(
                        Containers.Players(), EventType.ON_PLAYER_LOGIN, ON_PLAYER_LOGIN, this));
    }

    @Override
    public boolean onCommand(String command, Player player, String params) {
        if (!GameSettings.AUTO_HUNT.get().enabled() || (player == null)) {
            return false;
        }

        if (GameSettings.AUTO_HUNT.get().premiumOnly() && !Premiums.isOn(player)) {
            player.tell(ScreenTextShown.of(ServerText.PREMIUM_ONLY_COMMAND, Duration.ofSeconds(5)));
            player.tell(ServerText.PREMIUM_ONLY_COMMAND);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        switch (command) {
            case "play": {
                if (params != null) {
                    final String[] paramArray = params.toLowerCase(Locale.ROOT).split(" ");
                    COMMAND:
                    switch (paramArray[0]) {
                        case "attack": {
                            if (AutoPlayChoices.useOf(player).isAutoAction(AUTO_ATTACK_ACTION)) {
                                AutoPlayChoices.useOf(player).removeAutoAction(AUTO_ATTACK_ACTION);
                            } else {
                                AutoPlayChoices.useOf(player).addAutoAction(AUTO_ATTACK_ACTION);
                            }
                            break COMMAND;
                        }
                        case "loot": {
                            AutoPlayChoices.huntOf(player)
                                    .setPickup(!AutoPlayChoices.huntOf(player).doPickup());
                            break COMMAND;
                        }
                        case "respect": {
                            AutoPlayChoices.huntOf(player)
                                    .setRespectfulHunting(
                                            !AutoPlayChoices.huntOf(player).isRespectfulHunting());
                            break COMMAND;
                        }
                        case "range": {
                            AutoPlayChoices.huntOf(player)
                                    .setShortRange(
                                            !AutoPlayChoices.huntOf(player).isShortRange());
                            break COMMAND;
                        }
                        case "mode0": {
                            AutoPlayChoices.huntOf(player).setNextTargetMode(0);
                            break COMMAND;
                        }
                        case "mode1": {
                            AutoPlayChoices.huntOf(player).setNextTargetMode(1);
                            break COMMAND;
                        }
                        case "mode2": {
                            AutoPlayChoices.huntOf(player).setNextTargetMode(2);
                            break COMMAND;
                        }
                        case "mode3": {
                            AutoPlayChoices.huntOf(player).setNextTargetMode(3);
                            break COMMAND;
                        }
                        case "percent": {
                            if ((paramArray.length > 1) && StringUtils.isNumeric(paramArray[1])) {
                                AutoPlayChoices.huntOf(player)
                                        .setAutoPotionPercent(
                                                Math.max(0, Math.min(100, Integer.parseInt(paramArray[1]))));
                            }
                            break COMMAND;
                        }
                        case "start": {
                            AutoPlayTaskManager.getInstance().startAutoPlay(player);
                            AutoUseTaskManager.getInstance().startAutoUseTask(player);
                            break COMMAND;
                        }
                        case "stop": {
                            AutoPlayTaskManager.getInstance().stopAutoPlay(player);
                            AutoUseTaskManager.getInstance().stopAutoUseTask(player);
                            break COMMAND;
                        }
                    }
                }

                final HtmlDialog html = new HtmlDialog();
                String content = HtmCache.getInstance().getHtm(player, "data/html/mods/AutoPlay/Main.htm");

                content = content.replace(
                        "%attack%",
                        AutoPlayChoices.useOf(player).isAutoAction(AUTO_ATTACK_ACTION)
                                ? "L2UI.CheckBox_checked"
                                : "L2UI.CheckBox");
                content = content.replace(
                        "%loot%",
                        AutoPlayChoices.huntOf(player).doPickup() ? "L2UI.CheckBox_checked" : "L2UI.CheckBox");
                content = content.replace(
                        "%respect%",
                        AutoPlayChoices.huntOf(player).isRespectfulHunting()
                                ? "L2UI.CheckBox_checked"
                                : "L2UI.CheckBox");
                content = content.replace(
                        "%range%",
                        !AutoPlayChoices.huntOf(player).isShortRange() ? "L2UI.CheckBox_checked" : "L2UI.CheckBox");

                content = content.replace(
                        "%mode0%",
                        AutoPlayChoices.huntOf(player).getNextTargetMode() == 0
                                ? "L2UI_CH3.radiobutton2"
                                : "L2UI_CH3.radiobutton1");
                content = content.replace(
                        "%mode1%",
                        AutoPlayChoices.huntOf(player).getNextTargetMode() == 1
                                ? "L2UI_CH3.radiobutton2"
                                : "L2UI_CH3.radiobutton1");
                content = content.replace(
                        "%mode2%",
                        AutoPlayChoices.huntOf(player).getNextTargetMode() == 2
                                ? "L2UI_CH3.radiobutton2"
                                : "L2UI_CH3.radiobutton1");
                content = content.replace(
                        "%mode3%",
                        AutoPlayChoices.huntOf(player).getNextTargetMode() == 3
                                ? "L2UI_CH3.radiobutton2"
                                : "L2UI_CH3.radiobutton1");

                content = content.replace(
                        "%skill_button%",
                        GameSettings.AUTO_HUNT.get().usesSkills()
                                ? "<br><table width=295><tr><td height=31><center><button action=\"bypass voice"
                                        + " .playskills\" value=\"Select Skills\" width=200 height=31"
                                        + " back=\"L2UI_CT1.Button_DF_Down\""
                                        + " fore=\"L2UI_CT1.Button_DF\"></center></td></tr></table>"
                                : "");
                content = content.replace(
                        "%item_button%",
                        GameSettings.AUTO_HUNT.get().usesItems()
                                ? "<br><table width=295><tr><td height=31><center><button action=\"bypass voice"
                                        + " .playitems\" value=\"Select Supply Items\" width=200 height=31"
                                        + " back=\"L2UI_CT1.Button_DF_Down\""
                                        + " fore=\"L2UI_CT1.Button_DF\"></center></td></tr></table>"
                                : "");
                content = content.replace(
                        "%potion_button%",
                        GameSettings.AUTO_HUNT.get().usesPotions()
                                ? "<br><table width=295><tr><td height=31><center><button action=\"bypass voice"
                                        + " .playpotion\" value=\"Select Healing Potion\" width=200 height=31"
                                        + " back=\"L2UI_CT1.Button_DF_Down\""
                                        + " fore=\"L2UI_CT1.Button_DF\"></center></td></tr><tr><td"
                                        + " height=31><center><table width=150><tr><td width=120><font"
                                        + " color=\"CDB67F\">HP Percent (%percent%)</font></td><td><edit"
                                        + " var=\"percentbox\" width=30 height=15></td><td><button value=\"Apply\""
                                        + " action=\"bypass voice .play percent $percentbox\" width=45 height=21"
                                        + " back=\"L2UI_CT1.Button_DF_Down\""
                                        + " fore=\"L2UI_CT1.Button_DF\"></td></tr></table></center></td></tr></table>"
                                : "");
                content = content.replace(
                        "%percent%",
                        String.valueOf(AutoPlayChoices.huntOf(player).getAutoPotionPercent()));

                if (AutoPlayers.isPlaying(player)) {
                    content = content.replace(
                            "%status_button%",
                            "<table width=295><tr><td height=31><center><table width=295><tr><td"
                                    + " height=31><center><button action=\"bypass voice .play stop\" value=\"Stop\""
                                    + " width=200 height=31 back=\"L2UI_CT1.Button_DF_Down\""
                                    + " fore=\"L2UI_CT1.Button_DF\"></td></tr></table></center></td></tr></table>");
                } else {
                    content = content.replace(
                            "%status_button%",
                            "<table width=295><tr><td height=31><center><table width=295><tr><td"
                                    + " height=31><center><button action=\"bypass voice .play start\" value=\"Start\""
                                    + " width=200 height=31 back=\"L2UI_CT1.Button_DF_Down\""
                                    + " fore=\"L2UI_CT1.Button_DF\"></td></tr></table></center></td></tr></table>");
                }

                html.setHtml(content);
                player.showHtml(html);
                break;
            }
            case "playskills": {
                final HtmlDialog html = new HtmlDialog();
                final String content = HtmCache.getInstance().getHtm(player, "data/html/mods/AutoPlay/Skills.htm");

                List<Skill> skills = new ArrayList<>();
                final Set<Skill> siegeSkills = new HashSet<>();
                final Skill[] siegeSkillArray = SkillData.getInstance().getSiegeSkills(true, true);
                if (siegeSkillArray != null) {
                    for (Skill s : siegeSkillArray) {
                        if (s != null) {
                            siegeSkills.add(s);
                        }
                    }
                }

                for (Skill skill : player.getAllSkills()) {
                    if (!siegeSkills.contains(skill)
                            && !skill.isPassive()
                            && !skill.isToggle()
                            && !skills.contains(skill)
                            && !GameSettings.AUTO_HUNT.get().neverSkills().contains(skill.getId())) {
                        skills.add(skill);
                    }
                }

                if (player.hasServitor() || player.hasPet()) {
                    final Summon summon = player.getSummon();
                    for (Skill skill : summon.getAllSkills()) {
                        if (!skill.isPassive()
                                && !skill.isToggle()
                                && !skills.contains(skill)
                                && !GameSettings.AUTO_HUNT.get().neverSkills().contains(skill.getId())) {
                            skills.add(skill);
                        }
                    }

                    for (Skill skill : PetSkillData.getInstance().getKnownSkills(summon)) {
                        if (!skill.isPassive()
                                && !skill.isToggle()
                                && !skills.contains(skill)
                                && !GameSettings.AUTO_HUNT.get().neverSkills().contains(skill.getId())) {
                            skills.add(skill);
                        }
                    }
                }

                for (Item item : player.getInventory().getPaperdollItems()) {
                    final ItemTemplate template = item.getTemplate();
                    if (template.hasSkills()) {
                        for (SkillHolder holder : template.getSkills()) {
                            final Skill skill = holder.getSkill();
                            if (skill != null) {
                                skills.remove(skill);
                            }
                        }
                    }

                    if (item.getEnchantOptions() != Item.DEFAULT_ENCHANT_OPTIONS) {
                        for (int id : item.getEnchantOptions()) {
                            final Options options = OptionData.getInstance().getOptions(id);
                            if ((options != null) && options.hasActivationSkills()) {
                                for (OptionSkillHolder holder : options.getActivationSkills()) {
                                    Skill skill = holder.skill();
                                    if (skill != null) {
                                        skills.remove(skill);
                                    }
                                }
                            }
                        }
                    }

                    if (item.isAugmented()) {
                        final Options options = OptionData.getInstance()
                                .getOptions(item.getAugmentation().getAugmentationId());
                        if ((options != null) && options.hasActivationSkills()) {
                            for (OptionSkillHolder holder : options.getActivationSkills()) {
                                final Skill skill = holder.skill();
                                if (skill != null) {
                                    skills.remove(skill);
                                }
                            }
                        }
                    }
                }

                final String[] paramArray = params == null ? new String[0] : params.split(" ");
                if (paramArray.length > 1) {
                    final Integer skillId = Integer.parseInt(paramArray[1]);
                    Skill knownSkill = player.getKnownSkill(skillId);
                    if ((knownSkill == null) && (player.hasServitor() || player.hasPet())) {
                        final Summon summon = player.getSummon();
                        knownSkill = summon.getKnownSkill(skillId);
                        if (knownSkill == null) {
                            knownSkill = PetSkillData.getInstance().getKnownSkill(summon, skillId);
                        }

                        if (knownSkill != null) {
                            break;
                        }
                    }

                    if (GameSettings.AUTO_HUNT.get().usesSkills()
                            && (knownSkill != null)
                            && skills.contains(knownSkill)) {
                        if (knownSkill.hasNegativeEffect()) {
                            if (AutoPlayChoices.useOf(player).isAutoSkill(skillId)) {
                                AutoPlayChoices.useOf(player).removeAutoSkill(skillId);
                            } else {
                                AutoPlayChoices.useOf(player).addAutoSkill(skillId);
                            }
                        } else {
                            if (AutoPlayChoices.useOf(player).isAutoBuff(skillId)) {
                                AutoPlayChoices.useOf(player).removeAutoBuff(skillId);
                            } else {
                                AutoPlayChoices.useOf(player).addAutoBuff(skillId);
                            }
                        }
                    }
                }

                final int max = HtmlUtil.countPageNumber(skills.size(), PAGE_LIMIT);
                int page = params == null ? 1 : Integer.parseInt(paramArray[0]);
                if (page > max) {
                    page = max;
                }

                final StringBuilder sb = new StringBuilder();
                skills = skills.subList(
                        Math.max(0, (page - 1) * PAGE_LIMIT), Math.min(page * PAGE_LIMIT, skills.size()));
                if (skills.isEmpty()) {
                    sb.append("<center><br>No skills found.<br></center>");
                } else {
                    int row = 0;
                    for (Skill skill : skills) {
                        sb.append(
                                ((row % 2) == 0
                                        ? "<table width=\"295\" bgcolor=\"000000\"><tr>"
                                        : "<table width=\"295\"><tr>"));
                        if (AutoPlayChoices.useOf(player).isAutoBuff(skill.getId())
                                || AutoPlayChoices.useOf(player).isAutoSkill(skill.getId())) {
                            sb.append("<td height=40 width=40><img src=\"" + skill.getIcon()
                                    + "\" width=32 height=32></td><td width=190>" + skill.getName()
                                    + "</td><td><button value=\" \" action=\"bypass voice .playskills " + page
                                    + " " + skill.getId()
                                    + "\" width=32 height=32 back=\"L2UI_CH3.mapbutton_zoomout2\""
                                    + " fore=\"L2UI_CH3.mapbutton_zoomout1\"></td>");
                        } else {
                            sb.append("<td height=40 width=40><img src=\"" + skill.getIcon()
                                    + "\" width=32 height=32></td><td width=190><font color=\"B09878\">"
                                    + skill.getName()
                                    + "</font></td><td><button value=\" \" action=\"bypass voice .playskills "
                                    + page + " " + skill.getId()
                                    + "\" width=32 height=32 back=\"L2UI_CH3.mapbutton_zoomin2\""
                                    + " fore=\"L2UI_CH3.mapbutton_zoomin1\"></td>");
                        }
                        sb.append("</tr></table><img src=\"L2UI.SquareGray\" width=295 height=1>");
                    }

                    sb.append("<br><img src=\"L2UI.SquareGray\" width=295 height=1><table width=\"100%\""
                            + " bgcolor=000000><tr>");
                    if (page > 1) {
                        sb.append("<td align=left width=70><a action=\"bypass voice .playskills " + (page - 1)
                                + "\"><font color=\"CDB67F\">Previous</font></a></td>");
                    } else {
                        sb.append("<td align=left width=70><font color=\"B09878\">Previous</font></td>");
                    }
                    sb.append("<td align=center width=100>Page " + page + " of " + max + "</td>");
                    if (page < max) {
                        sb.append("<td align=right width=70><a action=\"bypass voice .playskills " + (page + 1)
                                + "\"><font color=\"CDB67F\">Next</font></a></td>");
                    } else {
                        sb.append("<td align=right width=70><font color=\"B09878\">Next</font></td>");
                    }
                    sb.append("</tr></table><img src=\"L2UI.SquareGray\" width=295 height=1>");
                }

                html.setHtml(content.replace("%skills%", sb.toString()));
                player.showHtml(html);
                break;
            }
            case "playitems": {
                final HtmlDialog html = new HtmlDialog();
                final String content = HtmCache.getInstance().getHtm(player, "data/html/mods/AutoPlay/Items.htm");

                List<ItemTemplate> items = new ArrayList<>();
                ITEM_SEARCH:
                for (Item item : player.getInventory().getItems()) {
                    final ItemTemplate template = item.getTemplate();
                    if (item.isEtcItem()
                            && template.hasSkills()
                            && !GameSettings.AUTO_HUNT.get().neverItems().contains(item.getId())) {
                        for (SkillHolder holder : template.getSkills()) {
                            final Skill skill = holder.getSkill();
                            if ((skill != null)
                                    && skill.isContinuous()
                                    && (skill.getAbnormalType() != AbnormalType.HP_RECOVER)
                                    && !items.contains(template)) {
                                items.add(template);
                                continue ITEM_SEARCH;
                            }
                        }
                    }
                }

                final String[] paramArray = params == null ? new String[0] : params.split(" ");
                if (paramArray.length > 1) {
                    final int itemId = Integer.parseInt(paramArray[1]);
                    if (GameSettings.AUTO_HUNT.get().usesItems()
                            && items.contains(ItemData.getInstance().getTemplate(itemId))) {
                        if (AutoPlayChoices.useOf(player).isAutoSupplyItem(itemId)) {
                            AutoPlayChoices.useOf(player).removeAutoSupplyItem(itemId);
                        } else {
                            AutoPlayChoices.useOf(player).addAutoSupplyItem(itemId);
                        }
                    }
                }

                final int max = HtmlUtil.countPageNumber(items.size(), PAGE_LIMIT);
                int page = params == null ? 1 : Integer.parseInt(paramArray[0]);
                if (page > max) {
                    page = max;
                }

                final StringBuilder sb = new StringBuilder();
                items = items.subList(Math.max(0, (page - 1) * PAGE_LIMIT), Math.min(page * PAGE_LIMIT, items.size()));
                if (items.isEmpty()) {
                    sb.append("<center><br>No items found.<br></center>");
                } else {
                    int row = 0;
                    for (ItemTemplate template : items) {
                        sb.append(
                                ((row % 2) == 0
                                        ? "<table width=\"295\" bgcolor=\"000000\"><tr>"
                                        : "<table width=\"295\"><tr>"));
                        if (AutoPlayChoices.useOf(player).isAutoSupplyItem(template.getId())) {
                            sb.append("<td height=40 width=40><img src=\"" + template.getIcon()
                                    + "\" width=32 height=32></td><td width=190>" + template.getName()
                                    + "</td><td><button value=\" \" action=\"bypass voice .playitems " + page
                                    + " " + template.getId()
                                    + "\" width=32 height=32 back=\"L2UI_CH3.mapbutton_zoomout2\""
                                    + " fore=\"L2UI_CH3.mapbutton_zoomout1\"></td>");
                        } else {
                            sb.append("<td height=40 width=40><img src=\"" + template.getIcon()
                                    + "\" width=32 height=32></td><td width=190><font color=\"B09878\">"
                                    + template.getName()
                                    + "</font></td><td><button value=\" \" action=\"bypass voice .playitems "
                                    + page + " " + template.getId()
                                    + "\" width=32 height=32 back=\"L2UI_CH3.mapbutton_zoomin2\""
                                    + " fore=\"L2UI_CH3.mapbutton_zoomin1\"></td>");
                        }
                        sb.append("</tr></table><img src=\"L2UI.SquareGray\" width=295 height=1>");
                    }

                    sb.append("<br><img src=\"L2UI.SquareGray\" width=295 height=1><table width=\"100%\""
                            + " bgcolor=000000><tr>");
                    if (page > 1) {
                        sb.append("<td align=left width=70><a action=\"bypass voice .playitems " + (page - 1)
                                + "\"><font color=\"CDB67F\">Previous</font></a></td>");
                    } else {
                        sb.append("<td align=left width=70><font color=\"B09878\">Previous</font></td>");
                    }
                    sb.append("<td align=center width=100>Page " + page + " of " + max + "</td>");
                    if (page < max) {
                        sb.append("<td align=right width=70><a action=\"bypass voice .playitems " + (page + 1)
                                + "\"><font color=\"CDB67F\">Next</font></a></td>");
                    } else {
                        sb.append("<td align=right width=70><font color=\"B09878\">Next</font></td>");
                    }
                    sb.append("</tr></table><img src=\"L2UI.SquareGray\" width=295 height=1>");
                }

                html.setHtml(content.replace("%items%", sb.toString()));
                player.showHtml(html);
                break;
            }
            case "playpotion": {
                final HtmlDialog html = new HtmlDialog();
                final String content = HtmCache.getInstance().getHtm(player, "data/html/mods/AutoPlay/Potion.htm");

                List<ItemTemplate> items = new ArrayList<>();
                POTION_SEARCH:
                for (Item item : player.getInventory().getItems()) {
                    final ItemTemplate template = item.getTemplate();
                    if (item.isEtcItem()
                            && template.hasSkills()
                            && !GameSettings.AUTO_HUNT.get().neverItems().contains(item.getId())) {
                        for (SkillHolder holder : template.getSkills()) {
                            final Skill skill = holder.getSkill();
                            if ((skill != null)
                                    && (skill.getAbnormalType() == AbnormalType.HP_RECOVER)
                                    && !items.contains(template)) {
                                items.add(template);
                                continue POTION_SEARCH;
                            }
                        }
                    }
                }

                final String[] paramArray = params == null ? new String[0] : params.split(" ");
                if (paramArray.length > 1) {
                    final int itemId = Integer.parseInt(paramArray[1]);
                    if (GameSettings.AUTO_HUNT.get().usesPotions()
                            && items.contains(ItemData.getInstance().getTemplate(itemId))) {
                        if (AutoPlayChoices.useOf(player).getAutoPotionItem() == itemId) {
                            AutoPlayChoices.useOf(player).setAutoPotionItem(0);
                        } else {
                            AutoPlayChoices.useOf(player).setAutoPotionItem(itemId);
                        }
                    }
                }

                final int max = HtmlUtil.countPageNumber(items.size(), PAGE_LIMIT);
                int page = params == null ? 1 : Integer.parseInt(paramArray[0]);
                if (page > max) {
                    page = max;
                }

                final StringBuilder sb = new StringBuilder();
                items = items.subList(Math.max(0, (page - 1) * PAGE_LIMIT), Math.min(page * PAGE_LIMIT, items.size()));
                if (items.isEmpty()) {
                    sb.append("<center><br>No potions found.<br></center>");
                } else {
                    int row = 0;
                    for (ItemTemplate template : items) {
                        sb.append(
                                ((row % 2) == 0
                                        ? "<table width=\"295\" bgcolor=\"000000\"><tr>"
                                        : "<table width=\"295\"><tr>"));
                        if (AutoPlayChoices.useOf(player).getAutoPotionItem() == template.getId()) {
                            sb.append("<td height=40 width=40><img src=\"" + template.getIcon()
                                    + "\" width=32 height=32></td><td width=190>" + template.getName()
                                    + "</td><td><button value=\" \" action=\"bypass voice .playpotion " + page
                                    + " " + template.getId()
                                    + "\" width=32 height=32 back=\"L2UI_CH3.mapbutton_zoomout2\""
                                    + " fore=\"L2UI_CH3.mapbutton_zoomout1\"></td>");
                        } else {
                            sb.append("<td height=40 width=40><img src=\"" + template.getIcon()
                                    + "\" width=32 height=32></td><td width=190><font color=\"B09878\">"
                                    + template.getName()
                                    + "</font></td><td><button value=\" \" action=\"bypass voice .playpotion "
                                    + page + " " + template.getId()
                                    + "\" width=32 height=32 back=\"L2UI_CH3.mapbutton_zoomin2\""
                                    + " fore=\"L2UI_CH3.mapbutton_zoomin1\"></td>");
                        }
                        sb.append("</tr></table><img src=\"L2UI.SquareGray\" width=295 height=1>");
                    }

                    sb.append("<br><img src=\"L2UI.SquareGray\" width=295 height=1><table width=\"100%\""
                            + " bgcolor=000000><tr>");
                    if (page > 1) {
                        sb.append("<td align=left width=70><a action=\"bypass voice .playpotion " + (page - 1)
                                + "\"><font color=\"CDB67F\">Previous</font></a></td>");
                    } else {
                        sb.append("<td align=left width=70><font color=\"B09878\">Previous</font></td>");
                    }
                    sb.append("<td align=center width=100>Page " + page + " of " + max + "</td>");
                    if (page < max) {
                        sb.append("<td align=right width=70><a action=\"bypass voice .playpotion " + (page + 1)
                                + "\"><font color=\"CDB67F\">Next</font></a></td>");
                    } else {
                        sb.append("<td align=right width=70><font color=\"B09878\">Next</font></td>");
                    }
                    sb.append("</tr></table><img src=\"L2UI.SquareGray\" width=295 height=1>");
                }

                html.setHtml(content.replace("%items%", sb.toString()));
                player.showHtml(html);
                break;
            }
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return VOICED_COMMANDS;
    }
}
