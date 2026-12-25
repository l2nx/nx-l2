/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.managers;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.BuffSales.BuffOffer;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreWindows;
import app.l2nx.highfive.util.FormatUtil;
import app.l2nx.highfive.util.HtmlUtil;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * @author St3eT
 */
@Slf4j
public class SellBuffsManager implements IXmlReader {

    private static final String HTML_FOLDER = "data/html/mods/SellBuffs/";

    // Static data, published read-only when the load ends.
    private IntSet allowedBuffs = IntSets.EMPTY_SET;
    private IntSet loadingAllowedBuffs;

    protected SellBuffsManager() {
        load();
    }

    @Override
    public void load() {
        if (GameSettings.BUFF_SALE.get().enabled()) {
            loadingAllowedBuffs = new IntOpenHashSet();
            parseDatapackFile("data/SellBuffData.xml");
            allowedBuffs = IntSets.unmodifiable(loadingAllowedBuffs);
            loadingAllowedBuffs = null;
            log.info("Loaded {} allowed buffs.", allowedBuffs.size());
        }
    }

    @Override
    public void parseDocument(Document document, File file) {
        final NodeList node = document.getDocumentElement().getElementsByTagName("skill");
        for (int i = 0; i < node.getLength(); ++i) {
            final Element elem = (Element) node.item(i);
            final int skillId = Integer.parseInt(elem.getAttribute("id"));
            loadingAllowedBuffs.add(skillId);
        }
    }

    public void sendSellMenu(Player player) {
        final String html = HtmCache.getInstance()
                .getHtm(player, HTML_FOLDER + (BuffSales.isOpen(player) ? "BuffMenu_already.html" : "BuffMenu.html"));
        CommunityBoardHandler.separateAndSend(html, player);
    }

    public void sendBuffChoiceMenu(Player player, int index) {
        String html = HtmCache.getInstance().getHtm(player, HTML_FOLDER + "BuffChoice.html");
        html = html.replace("%list%", buildSkillMenu(player, index));
        CommunityBoardHandler.separateAndSend(html, player);
    }

    public void sendBuffEditMenu(Player player) {
        String html = HtmCache.getInstance().getHtm(player, HTML_FOLDER + "BuffChoice.html");
        html = html.replace("%list%", buildEditMenu(player));
        CommunityBoardHandler.separateAndSend(html, player);
    }

    public void sendBuffMenu(Player player, Player seller, int index) {
        if (!BuffSales.isOpen(seller) || BuffSales.offersOf(seller).isEmpty()) {
            return;
        }

        String html = HtmCache.getInstance().getHtm(player, HTML_FOLDER + "BuffBuyMenu.html");
        html = html.replace("%list%", buildBuffMenu(seller, index));
        CommunityBoardHandler.separateAndSend(html, player);
    }

    public void startSellBuffs(Player player, String title) {
        Postures.sitDown(player);
        PrivateStores.open(player, PrivateStoreType.PACKAGE_SELL);
        BuffSales.open(player);
        StoreLists.sellListOf(player).setTitle(title);
        StoreLists.sellListOf(player).setSoldAsAWhole(true);
        player.broadcastUserInfo();
        Replication.emit(player, StoreWindows.signOf(player));
        sendSellMenu(player);
    }

    public void stopSellBuffs(Player player) {
        PrivateStores.close(player);
        player.broadcastUserInfo();
        sendSellMenu(player);
    }

    private String buildBuffMenu(Player seller, int index) {
        final int ceiling = 10;
        int nextIndex = -1;
        int previousIndex = -1;
        int emptyFields = 0;
        final StringBuilder sb = new StringBuilder();
        final List<BuffOffer> sellList = new ArrayList<>();

        int count = 0;
        for (BuffOffer offer : BuffSales.offersOf(seller)) {
            count++;
            if ((count > index) && (count <= (ceiling + index))) {
                sellList.add(offer);
            }
        }

        if ((count > 10) && (count > (index + 10))) {
            nextIndex = index + 10;
        }

        if (index >= 10) {
            previousIndex = index - 10;
        }

        emptyFields = ceiling - sellList.size();

        sb.append("<br>");
        sb.append(HtmlUtil.getMpGauge(250, (long) seller.getCurrentMp(), seller.getMaxMp(), false));
        sb.append("<br>");

        sb.append("<table border=0 cellpadding=0 cellspacing=0 background=\"L2UI_CH3.refinewnd_back_Pattern\">");
        sb.append("<tr><td><br><br><br></td></tr>");
        sb.append("<tr>");
        sb.append("<td fixwidth=\"20\"></td>");
        sb.append("<td> <button action=\"\" value=\"Icon\" width=75 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Name\" width=155 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Level\" width=85 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"MP Cost\" width=100 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Price\" width=140 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Player\" width=90 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\""
                + " fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\"> </td>");
        sb.append(
                "<td> <button action=\"\" value=\"Pet\" width=90 height=23 back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\""
                        + " fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\"> </td>");
        sb.append("<td fixwidth=\"20\"></td>");
        sb.append("<tr><td><br></td></tr>");
        sb.append("</tr>");

        for (BuffOffer offer : sellList) {
            final Skill skill = seller.getKnownSkill(offer.skillId());
            if (skill == null) {
                emptyFields++;
                continue;
            }

            final ItemTemplate item = ItemData.getInstance()
                    .getTemplate(GameSettings.BUFF_SALE.get().paymentItem());

            sb.append("<tr>");
            sb.append("<td fixwidth=\"20\"></td>");
            sb.append("<td align=center><img src=\"" + skill.getIcon() + "\" width=\"32\" height=\"32\"></td>");
            sb.append("<td align=center>" + skill.getName()
                    + (skill.getLevel() > 100
                            ? "<font color=\"LEVEL\"> + " + (skill.getLevel() % 100) + "</font></td>"
                            : "</td>"));
            sb.append("<td align=center>"
                    + ((skill.getLevel() > 100) ? SkillData.getInstance().getMaxLevel(skill.getId()) : skill.getLevel())
                    + "</td>");
            sb.append("<td align=center> <font color=\"1E90FF\">"
                    + (skill.getMpConsume() * GameSettings.BUFF_SALE.get().mpMultiplier()) + "</font></td>");
            sb.append("<td align=center> " + FormatUtil.formatAdena(offer.price()) + " <font color=\"LEVEL\"> "
                    + (item != null ? item.getName() : "") + "</font> </td>");
            sb.append("<td align=center fixwidth=\"50\"><button value=\"Buy Buff\" action=\"bypass -h sellbuffbuyskill "
                    + seller.getObjectId() + " " + skill.getId() + " " + offer.price() + " " + index
                    + "\" width=\"85\" height=\"26\" back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td>");
            sb.append("<td align=center fixwidth=\"50\"><button value=\"Buy Buff\" action=\"bypass -h"
                    + " sellbuffbuyskillPet "
                    + seller.getObjectId() + " " + skill.getId() + " " + offer.price() + " " + index
                    + "\" width=\"85\" height=\"26\" back=\"L2UI_ct1.button_df\""
                    + " fore=\"L2UI_ct1.button_df\"></td>");
            sb.append("</tr>");
            sb.append("<tr><td><br><br></td></tr>");
        }

        for (int i = 0; i < emptyFields; i++) {
            sb.append("<tr>");
            sb.append("<td fixwidth=\"20\" height=\"32\"></td>");
            sb.append("<td align=center></td>");
            sb.append("<td align=left></td>");
            sb.append("<td align=center></td>");
            sb.append("<td align=center></font></td>");
            sb.append("<td align=center></td>");
            sb.append("<td align=center fixwidth=\"50\"></td>");
            sb.append("</tr>");
            sb.append("<tr><td><br><br></td></tr>");
        }

        sb.append("</table>");

        sb.append("<table width=\"250\" border=\"0\">");
        sb.append("<tr>");

        if (previousIndex > -1) {
            sb.append("<td align=left><button value=\"Previous Page\" action=\"bypass -h sellbuffbuymenu "
                    + seller.getObjectId() + " " + previousIndex
                    + "\" width=\"100\" height=\"30\" back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td>");
        }

        if (nextIndex > -1) {
            sb.append("<td align=right><button value=\"Next Page\" action=\"bypass -h sellbuffbuymenu "
                    + seller.getObjectId() + " " + nextIndex
                    + "\" width=\"100\" height=\"30\" back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td>");
        }
        sb.append("</tr>");
        sb.append("</table>");
        return sb.toString();
    }

    private String buildEditMenu(Player player) {
        final StringBuilder sb = new StringBuilder();

        sb.append("<table border=0 cellpadding=0 cellspacing=0 background=\"L2UI_CH3.refinewnd_back_Pattern\">");
        sb.append("<tr><td><br><br><br></td></tr>");
        sb.append("<tr>");
        sb.append("<td fixwidth=\"10\"></td>");
        sb.append("<td> <button action=\"\" value=\"Icon\" width=75 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Name\" width=150 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Level\" width=75 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Old Price\" width=100 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\""
                + " fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\"> </td>");
        sb.append("<td> <button action=\"\" value=\"New Price\" width=125 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\""
                + " fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\"> </td>");
        sb.append("<td> <button action=\"\" value=\"Action\" width=125 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\""
                + " fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\"> </td>");
        sb.append("<td> <button action=\"\" value=\"Remove\" width=85 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\""
                + " fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\"> </td>");
        sb.append("<td fixwidth=\"20\"></td>");
        sb.append("</tr>");

        if (BuffSales.offersOf(player).isEmpty()) {
            sb.append("</table>");
            sb.append("<br><br><br>");
            sb.append("You don't have added any buffs yet!");
        } else {
            for (BuffOffer offer : BuffSales.offersOf(player)) {
                final Skill skill = player.getKnownSkill(offer.skillId());
                if (skill == null) {
                    // The seller has it no longer, and may only take the offer off the list.
                    sb.append("<tr><td fixwidth=\"20\"></td><td></td>");
                    sb.append("<td align=left>"
                            + SkillData.getInstance()
                                    .getSkill(offer.skillId(), 1)
                                    .getName() + "</td>");
                    sb.append("<td></td>");
                    sb.append(
                            "<td align=center> " + FormatUtil.formatAdena(offer.price()) + " </td><td></td><td></td>");
                    sb.append(removeButton(offer));
                    sb.append("</tr>");
                    sb.append("<tr><td><br><br></td></tr>");
                    continue;
                }

                sb.append("<tr>");
                sb.append("<td fixwidth=\"20\"></td>");
                sb.append("<td align=center><img src=\"" + skill.getIcon() + "\" width=\"32\" height=\"32\"></td>");
                sb.append("<td align=left>" + skill.getName()
                        + (skill.getLevel() > 100
                                ? "<font color=\"LEVEL\"> + " + (skill.getLevel() % 100) + "</font></td>"
                                : "</td>"));
                sb.append("<td align=center>"
                        + ((skill.getLevel() > 100)
                                ? SkillData.getInstance().getMaxLevel(skill.getId())
                                : skill.getLevel())
                        + "</td>");
                sb.append("<td align=center> " + FormatUtil.formatAdena(offer.price()) + " </td>");
                sb.append("<td align=center><edit var=\"price_" + skill.getId() + "\" width=120 type=\"number\"></td>");
                sb.append("<td align=center><button value=\"Edit\" action=\"bypass -h sellbuffchangeprice "
                        + skill.getId() + " $price_" + skill.getId()
                        + "\" width=\"85\" height=\"26\" back=\"L2UI_ct1.button_df\""
                        + " fore=\"L2UI_ct1.button_df\"></td>");
                sb.append(removeButton(offer));
                sb.append("</tr>");
                sb.append("<tr><td><br><br></td></tr>");
            }
            sb.append("</table>");
        }

        return sb.toString();
    }

    private static String removeButton(BuffOffer offer) {
        return "<td align=center><button value=\" X \" action=\"bypass -h sellbuffremove " + offer.skillId()
                + "\" width=\"26\" height=\"26\" back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td>";
    }

    private String buildSkillMenu(Player player, int index) {
        final int ceiling = index + 10;
        int nextIndex = -1;
        int previousIndex = -1;
        final StringBuilder sb = new StringBuilder();
        final List<Skill> skillList = new ArrayList<>();

        int count = 0;
        for (Skill skill : player.getAllSkills()) {
            if (allowedBuffs.contains(skill.getId()) && (BuffSales.offerOf(player, skill.getId()) == null)) {
                count++;

                if ((count > index) && (count <= ceiling)) {
                    skillList.add(skill);
                }
            }
        }

        if ((count > 10) && (count > (index + 10))) {
            nextIndex = index + 10;
        }

        if (index >= 10) {
            previousIndex = index - 10;
        }

        sb.append("<table border=0 cellpadding=0 cellspacing=0 background=\"L2UI_CH3.refinewnd_back_Pattern\">");
        sb.append("<tr><td><br><br><br></td></tr>");
        sb.append("<tr>");
        sb.append("<td fixwidth=\"10\"></td>");
        sb.append("<td> <button action=\"\" value=\"Icon\" width=100 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Name\" width=175 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Level\" width=150 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Price\" width=150 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\" fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\">"
                + " </td>");
        sb.append("<td> <button action=\"\" value=\"Action\" width=125 height=23"
                + " back=\"L2UI_CT1.OlympiadWnd_DF_Watch_Down\""
                + " fore=\"L2UI_CT1.OlympiadWnd_DF_Watch\"> </td>");
        sb.append("<td fixwidth=\"20\"></td>");
        sb.append("</tr>");

        if (skillList.isEmpty()) {
            sb.append("</table>");
            sb.append("<br><br><br>");
            sb.append("At this moment you cannot add any buffs!");
        } else {
            for (Skill skill : skillList) {
                sb.append("<tr>");
                sb.append("<td fixwidth=\"20\"></td>");
                sb.append("<td align=center><img src=\"" + skill.getIcon() + "\" width=\"32\" height=\"32\"></td>");
                sb.append("<td align=left>" + skill.getName()
                        + (skill.getLevel() > 100
                                ? "<font color=\"LEVEL\"> + " + (skill.getLevel() % 100) + "</font></td>"
                                : "</td>"));
                sb.append("<td align=center>"
                        + ((skill.getLevel() > 100)
                                ? SkillData.getInstance().getMaxLevel(skill.getId())
                                : skill.getLevel())
                        + "</td>");
                sb.append("<td align=center><edit var=\"price_" + skill.getId() + "\" width=120 type=\"number\"></td>");
                sb.append("<td align=center fixwidth=\"50\"><button value=\"Add Buff\" action=\"bypass -h"
                        + " sellbuffaddskill "
                        + skill.getId() + " $price_" + skill.getId()
                        + "\" width=\"85\" height=\"26\" back=\"L2UI_ct1.button_df\""
                        + " fore=\"L2UI_ct1.button_df\"></td>");
                sb.append("</tr>");
                sb.append("<tr><td><br><br></td></tr>");
            }
            sb.append("</table>");
        }

        sb.append("<table width=\"250\" border=\"0\">");
        sb.append("<tr>");

        if (previousIndex > -1) {
            sb.append("<td align=left><button value=\"Previous Page\" action=\"bypass -h sellbuffadd " + previousIndex
                    + "\" width=\"100\" height=\"30\" back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td>");
        }

        if (nextIndex > -1) {
            sb.append("<td align=right><button value=\"Next Page\" action=\"bypass -h sellbuffadd " + nextIndex
                    + "\" width=\"100\" height=\"30\" back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td>");
        }
        sb.append("</tr>");
        sb.append("</table>");
        return sb.toString();
    }

    /** Tells the player why not. */
    public boolean canStartSellBuffs(Player player) {
        if (player.isAlikeDead()) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_FEIGNING_DEATH);
            return false;
        } else if (OlympiadMatches.isInArena(player)
                || OlympiadManager.getInstance().isRegistered(player)) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_IN_OLYMPIAD);
            return false;
        } else if (EventPlayers.isRegistered(player)) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_IN_EVENT);
            return false;
        } else if (CursedHolders.isHolder(player) || (Karma.of(player) > 0)) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_WHILE_CHAOTIC);
            return false;
        } else if (Duels.isInDuel(player)) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_IN_DUEL);
            return false;
        } else if (Angling.isFishing(player)) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_WHILE_FISHING);
            return false;
        } else if (player.isMounted() || player.isFlyingMounted() || player.isFlying()) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_MOUNTED);
            return false;
        } else if (Shapes.isTransformed(player)) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_TRANSFORMED);
            return false;
        } else if (player.isInsideZone(ZoneId.NO_STORE) || !player.isInsideZone(ZoneId.PEACE) || player.isJailed()) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_HERE);
            return false;
        }

        if (!player.getAccessLevel().allowTransaction()) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return false;
        }

        if (AttackStanceTaskManager.getInstance().hasAttackStanceTask(player)) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_IN_COMBAT);
            return false;
        }

        if (player.isCastingNow()) {
            player.tell(ServerText.CANNOT_SELL_BUFFS_WHILE_CASTING);
            return false;
        }

        // It is a private store too, and keeps the same distance to others.
        return PrivateStores.mayOpenHere(player);
    }

    public static SellBuffsManager getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final SellBuffsManager INSTANCE = new SellBuffsManager();
    }
}
