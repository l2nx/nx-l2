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
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.npc.DropType;
import app.l2nx.highfive.entity.actor.holders.npc.DropGroupHolder;
import app.l2nx.highfive.entity.actor.holders.npc.DropHolder;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.handler.IParseBoardHandler;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RadarControl;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowMiniMap;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.HtmlUtil;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.TimeUnit;

/**
 * @author yksdtc
 */
public class DropSearchBoard implements IParseBoardHandler {
    private static final String NAVIGATION_PATH = "data/html/CommunityBoard/Custom/navigation.html";
    private static final String[] COMMAND = {"_bbs_search_item", "_bbs_search_drop", "_bbs_npc_trace"};
    private static final int DROPS_PER_PAGE = 14;

    private class CBDropHolder {
        final int itemId;
        final int npcId;
        final byte npcLevel;
        final long min;
        final long max;
        final double chance;
        final boolean spoil;
        final boolean raid;

        public CBDropHolder(NpcTemplate npcTemplate, DropHolder dropHolder) {
            spoil = dropHolder.getDropType() == DropType.SPOIL;
            itemId = dropHolder.getItemId();
            npcId = npcTemplate.getId();
            npcLevel = npcTemplate.getLevel();
            min = dropHolder.getMin();
            max = dropHolder.getMax();
            chance = dropHolder.getChance();
            raid = npcTemplate.getType().equals("RaidBoss")
                    || npcTemplate.getType().equals("GrandBoss");
        }

        /**
         * only for debug
         */
        @Override
        public String toString() {
            return "DropHolder [itemId=" + itemId + ", npcId=" + npcId + ", npcLevel=" + npcLevel + ", min=" + min
                    + ", max=" + max + ", chance=" + chance + ", isSpoil=" + spoil + "]";
        }
    }

    private final Map<Integer, List<CBDropHolder>> DROP_INDEX_CACHE = new HashMap<>();

    // nonsupport items
    private static final Set<Integer> BLOCK_ID = new HashSet<>();

    static {
        BLOCK_ID.add(Inventory.ADENA_ID);
    }

    public DropSearchBoard() {
        buildDropIndex();
    }

    private void buildDropIndex() {
        NpcData.getInstance().getTemplates(npc -> npc.getDropGroups() != null).forEach(npcTemplate -> {
            for (DropGroupHolder dropGroup : npcTemplate.getDropGroups()) {
                final double chance = dropGroup.getChance() / 100;
                for (DropHolder dropHolder : dropGroup.getDropList()) {
                    addToDropList(
                            npcTemplate,
                            new DropHolder(
                                    dropHolder.getDropType(),
                                    dropHolder.getItemId(),
                                    dropHolder.getMin(),
                                    dropHolder.getMax(),
                                    dropHolder.getChance() * chance));
                }
            }
        });
        NpcData.getInstance().getTemplates(npc -> npc.getDropList() != null).forEach(npcTemplate -> {
            for (DropHolder dropHolder : npcTemplate.getDropList()) {
                addToDropList(npcTemplate, dropHolder);
            }
        });
        NpcData.getInstance().getTemplates(npc -> npc.getSpoilList() != null).forEach(npcTemplate -> {
            for (DropHolder dropHolder : npcTemplate.getSpoilList()) {
                addToDropList(npcTemplate, dropHolder);
            }
        });

        DROP_INDEX_CACHE.values().forEach(l -> l.sort((d1, d2) -> Byte.compare(d1.npcLevel, d2.npcLevel)));
    }

    private void addToDropList(NpcTemplate npcTemplate, DropHolder dropHolder) {
        if (BLOCK_ID.contains(dropHolder.getItemId())) {
            return;
        }

        List<CBDropHolder> dropList = DROP_INDEX_CACHE.get(dropHolder.getItemId());
        if (dropList == null) {
            dropList = new ArrayList<>();
            DROP_INDEX_CACHE.put(dropHolder.getItemId(), dropList);
        }

        dropList.add(new CBDropHolder(npcTemplate, dropHolder));
    }

    @Override
    public boolean onCommand(String command, Player player) {
        final String navigation = HtmCache.getInstance().getHtm(player, NAVIGATION_PATH);
        final String[] params = command.split(" ");
        String html = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/dropsearch/main.html");
        switch (params[0]) {
            case "_bbs_search_item": {
                final String itemName = buildItemName(params);
                final String result = buildItemSearchResult(itemName);
                html = html.replace("%searchResult%", result);
                break;
            }
            case "_bbs_search_drop": {
                final DecimalFormat chanceFormat = new DecimalFormat("0.00##");
                final int itemId = Integer.parseInt(params[1]);
                final int page = Math.max(1, Integer.parseInt(params[2]));
                final List<CBDropHolder> list = DROP_INDEX_CACHE.getOrDefault(itemId, List.of());
                final int pages = Math.max(1, HtmlUtil.countPageNumber(list.size(), DROPS_PER_PAGE));
                final int start = (page - 1) * DROPS_PER_PAGE;
                final int end = Math.min(list.size(), start + DROPS_PER_PAGE);
                final StringBuilder builder = new StringBuilder();
                final PlayerStat stat = player.getStat();
                final double dropAmountAdenaEffectBonus = stat.getBonusDropAdenaMultiplier();
                final double dropAmountEffectBonus = stat.getBonusDropAmountMultiplier();
                final double dropRateEffectBonus = stat.getBonusDropRateMultiplier();
                final double spoilRateEffectBonus = stat.getBonusSpoilRateMultiplier();
                for (int index = start; index < end; index++) {
                    final CBDropHolder cbDropHolder = list.get(index);

                    // real time server rate calculations
                    double rateChance = 1;
                    double rateAmount = 1;
                    if (cbDropHolder.spoil) {
                        rateChance = RatesConfig.RATE_SPOIL_DROP_CHANCE_MULTIPLIER;
                        rateAmount = RatesConfig.RATE_SPOIL_DROP_AMOUNT_MULTIPLIER;

                        // also check premium rates if available
                        if (PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED && player.hasPremiumStatus()) {
                            rateChance *= PremiumSystemConfig.PREMIUM_RATE_SPOIL_CHANCE;
                            rateAmount *= PremiumSystemConfig.PREMIUM_RATE_SPOIL_AMOUNT;
                        }

                        // bonus spoil rate effect
                        rateChance *= spoilRateEffectBonus;
                    } else {
                        final ItemTemplate item = ItemData.getInstance().getTemplate(cbDropHolder.itemId);
                        if (RatesConfig.RATE_DROP_CHANCE_BY_ID.get(cbDropHolder.itemId) != null) {
                            rateChance *= RatesConfig.RATE_DROP_CHANCE_BY_ID.get(cbDropHolder.itemId);
                            if ((cbDropHolder.itemId == Inventory.ADENA_ID) && (rateChance > 100)) {
                                rateChance = 100;
                            }
                        } else if (item.hasExImmediateEffect()) {
                            rateChance *= RatesConfig.RATE_HERB_DROP_CHANCE_MULTIPLIER;
                        } else if (cbDropHolder.raid) {
                            rateChance *= RatesConfig.RATE_RAID_DROP_CHANCE_MULTIPLIER;
                        } else {
                            rateChance *= RatesConfig.RATE_DEATH_DROP_CHANCE_MULTIPLIER;
                        }

                        if (RatesConfig.RATE_DROP_AMOUNT_BY_ID.get(cbDropHolder.itemId) != null) {
                            rateAmount *= RatesConfig.RATE_DROP_AMOUNT_BY_ID.get(cbDropHolder.itemId);
                        } else if (item.hasExImmediateEffect()) {
                            rateAmount *= RatesConfig.RATE_HERB_DROP_AMOUNT_MULTIPLIER;
                        } else if (cbDropHolder.raid) {
                            rateAmount *= RatesConfig.RATE_RAID_DROP_AMOUNT_MULTIPLIER;
                        } else {
                            rateAmount *= RatesConfig.RATE_DEATH_DROP_AMOUNT_MULTIPLIER;
                        }

                        // also check premium rates if available
                        if (PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED && player.hasPremiumStatus()) {
                            if (PremiumSystemConfig.PREMIUM_RATE_DROP_CHANCE_BY_ID.get(cbDropHolder.itemId) != null) {
                                rateChance *=
                                        PremiumSystemConfig.PREMIUM_RATE_DROP_CHANCE_BY_ID.get(cbDropHolder.itemId);
                            } else if (item.hasExImmediateEffect()) {
                                // TODO: Premium herb chance? :)
                            } else if (cbDropHolder.raid) {
                                // TODO: Premium raid chance? :)
                            } else {
                                rateChance *= PremiumSystemConfig.PREMIUM_RATE_DROP_CHANCE;
                            }

                            if (PremiumSystemConfig.PREMIUM_RATE_DROP_AMOUNT_BY_ID.get(cbDropHolder.itemId) != null) {
                                rateAmount *=
                                        PremiumSystemConfig.PREMIUM_RATE_DROP_AMOUNT_BY_ID.get(cbDropHolder.itemId);
                            } else if (item.hasExImmediateEffect()) {
                                // TODO: Premium herb amount? :)
                            } else if (cbDropHolder.raid) {
                                // TODO: Premium raid amount? :)
                            } else {
                                rateAmount *= PremiumSystemConfig.PREMIUM_RATE_DROP_AMOUNT;
                            }
                        }

                        // bonus drop amount effect
                        rateAmount *= dropAmountEffectBonus;
                        if (item.getId() == Inventory.ADENA_ID) {
                            rateAmount *= dropAmountAdenaEffectBonus;
                        }

                        // bonus drop rate effect
                        rateChance *= dropRateEffectBonus;
                    }

                    builder.append("<tr>");
                    builder.append("<td width=30>")
                            .append(cbDropHolder.npcLevel)
                            .append("</td>");
                    builder.append("<td width=170>")
                            .append("<a action=\"bypass _bbs_npc_trace " + cbDropHolder.npcId + "\">")
                            .append("&@")
                            .append(cbDropHolder.npcId)
                            .append(';')
                            .append("</a>")
                            .append("</td>");
                    builder.append("<td width=80 align=CENTER>")
                            .append(cbDropHolder.min * rateAmount)
                            .append('-')
                            .append(cbDropHolder.max * rateAmount)
                            .append("</td>");
                    builder.append("<td width=50 align=CENTER>")
                            .append(chanceFormat.format(cbDropHolder.chance * rateChance))
                            .append('%')
                            .append("</td>");
                    builder.append("<td width=50 align=CENTER>")
                            .append(cbDropHolder.spoil ? "Spoil" : "Drop")
                            .append("</td>");
                    builder.append("</tr>");
                }

                html = html.replace("%searchResult%", builder.toString());
                builder.setLength(0);

                builder.append("<tr>");
                for (int pageLink = 1; pageLink <= pages; pageLink++) {
                    builder.append("<td>")
                            .append("<a action=\"bypass -h _bbs_search_drop " + itemId + " " + pageLink
                                    + " $order $level\">")
                            .append(pageLink)
                            .append("</a>")
                            .append("</td>");
                }
                builder.append("</tr>");
                html = html.replace("%pages%", builder.toString());
                break;
            }
            case "_bbs_npc_trace": {
                final int npcId = Integer.parseInt(params[1]);
                final Spawn spawn = SpawnTable.getInstance().getAnySpawn(npcId);
                if (spawn == null) {
                    player.sendMessage("Cannot find any spawn. Maybe dropped by a boss or instance monster.");
                } else {
                    player.sendPacket(new ShowMiniMap(-1));
                    WorldPartition.loop()
                            .schedule(
                                    () -> {
                                        Radar.mark(player, spawn.getX(), spawn.getY(), spawn.getZ());
                                        player.sendPacket(
                                                new RadarControl(0, 2, spawn.getX(), spawn.getY(), spawn.getZ()));
                                    },
                                    500,
                                    TimeUnit.MILLISECONDS);
                }
                break;
            }
        }

        if (html != null) {
            html = html.replace("%navigation%", navigation);
            CommunityBoardHandler.separateAndSend(html, player);
        }

        return false;
    }

    /**
     * @param itemName
     * @return
     */
    private String buildItemSearchResult(String itemName) {
        int limit = 0;
        final Set<Integer> existInDropData = DROP_INDEX_CACHE.keySet();
        final List<ItemTemplate> items = new ArrayList<>();
        for (ItemTemplate item : ItemData.getInstance().getAllItems()) {
            if (item == null) {
                continue;
            }

            if (!existInDropData.contains(item.getId())) {
                continue;
            }

            if (item.getName().toLowerCase().contains(itemName.toLowerCase())) {
                items.add(item);
                limit++;
            }

            if (limit == 14) {
                break;
            }
        }

        if (items.isEmpty()) {
            return "<tr><td width=100 align=CENTER>No Match</td></tr>";
        }

        int line = 0;

        final StringBuilder builder = new StringBuilder(items.size() * 28);
        int i = 0;
        for (ItemTemplate item : items) {
            i++;
            if (i == 1) {
                line++;
                builder.append("<tr>");
            }

            String icon = item.getIcon();
            if (icon == null) {
                icon = "icon.etc_question_mark_i00";
            }

            builder.append("<td width=30 background=\"" + icon + "\">");
            builder.append("<button value=\" \" action=\"bypass _bbs_search_drop " + item.getId()
                    + " 1 $order $level\" width=30 height=30 back=\"\" fore=\"\">");
            builder.append("</td>");
            builder.append("<td width=200>");
            builder.append("&#").append(item.getId()).append(';');
            builder.append("</td>");

            if (i == 2) {
                builder.append("</tr>");
                i = 0;
            }
        }

        if ((i % 2) == 1) {
            builder.append("</tr>");
        }

        if (line < 7) {
            for (i = 0; i < (7 - line); i++) {
                builder.append("<tr><td height=36></td></tr>");
            }
        }

        return builder.toString();
    }

    /**
     * @param params
     * @return
     */
    private String buildItemName(String[] params) {
        final StringJoiner joiner = new StringJoiner(" ");
        for (int i = 1; i < params.length; i++) {
            joiner.add(params[i]);
        }

        return joiner.toString();
    }

    @Override
    public String[] getCommandList() {
        return COMMAND;
    }
}
