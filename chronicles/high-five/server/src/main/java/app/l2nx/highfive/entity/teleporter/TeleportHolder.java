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
package app.l2nx.highfive.entity.teleporter;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportType;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * Teleport holder
 * @author UnAfraid
 */
@Slf4j
public class TeleportHolder {

    @Getter
    private final String name;

    @Getter
    private final TeleportType type;

    @Getter
    private final List<TeleportLocation> locations = new ArrayList<>();

    /**
     * Constructor
     * @param name name of teleport list
     * @param type type of teleport list
     */
    public TeleportHolder(String name, TeleportType type) {
        this.name = name;
        this.type = type;
    }

    /**
     * Create new teleport location in this holder.
     * @param locData information about teleport location
     */
    public void registerLocation(StatSet locData) {
        locations.add(new TeleportLocation(locations.size(), locData));
    }

    /**
     * Gets teleport location with specific index.
     * @param locationId index of location (begins with {@code 0})
     * @return instance of {@link TeleportLocation} if found otherwise {@code null}
     */
    public TeleportLocation getLocation(int locationId) {
        return (locationId >= 0) && (locationId < locations.size()) ? locations.get(locationId) : null;
    }

    /**
     * Build HTML message from teleport list and send it to player.
     * @param player receiver of HTML message
     * @param npc teleporter
     */
    public void showTeleportList(Player player, Npc npc) {
        showTeleportList(player, npc, "npc_" + npc.getObjectId() + "_teleport");
    }

    /**
     * Build HTML message from teleport list and send it to player.
     * @param player receiver of HTML message
     * @param npc teleporter
     * @param bypass bypass used while building message
     */
    public void showTeleportList(Player player, Npc npc, String bypass) {
        if (isNoblesse() && !Ranks.isNoble(player)) {
            log.warn("{} requested noblesse teleport without being noble!", player);
            return;
        }

        // Build html
        final StringBuilder sb = new StringBuilder();
        final StringBuilder sbF = new StringBuilder();
        for (TeleportLocation loc : locations) {
            String finalName = loc.getName();
            String confirmDesc = loc.getName();
            if (shouldPayFee(player, loc)) {
                final long fee = calculateFee(player, loc);
                if (fee != 0) {
                    finalName += " - " + fee + " " + getItemName(loc.getFeeId());
                }
            }

            sb.append("<a action=\"bypass -h " + bypass + " " + name + " " + loc.getId() + "\" msg=\"811;" + confirmDesc
                    + "\">" + finalName + "</a><br1>");
        }
        sbF.append(sb.toString());

        // Send html message
        final HtmlDialog msg = new HtmlDialog(npc.getObjectId());
        msg.setFile(player, "data/html/teleporter/teleports.htm");
        msg.replace("%locations%", sbF.toString());
        player.showHtml(msg);
    }

    /**
     * Teleports player to final location
     * @param player player being teleported
     * @param npc teleporter
     * @param locId destination
     * @return whether the player is on the way; {@code false} when refused
     */
    public boolean doTeleport(Player player, Npc npc, int locId) {
        // Check if player is dead before other checks.
        if (player.isAlikeDead()) {
            return false;
        }

        if (isNoblesse() && !Ranks.isNoble(player)) {
            log.warn("{} requested noblesse teleport without being noble!", player);
            return false;
        }

        final TeleportLocation loc = getLocation(locId);
        if (loc == null) {
            log.warn("{} requested unknown teleport location {} within list {}!", player, locId, name);
            return false;
        }
        final boolean duringSieges = GameSettings.TELEPORT.get().duringSieges();

        // Check if castle is in siege.
        if (!duringSieges) {
            for (int castleId : loc.getCastleId()) {
                if (CastleManager.getInstance()
                        .getCastleById(castleId)
                        .getSiege()
                        .isInProgress()) {
                    player.tell(MessageKey.YOU_CANNOT_TELEPORT_TO_A_VILLAGE_THAT_IS_IN_A_SIEGE);
                    return false;
                }
            }
        }

        // Validate conditions for NORMAL teleport.
        if (isNormalTeleport()) {
            if (!duringSieges && npc.getCastle().getSiege().isInProgress()) {
                final HtmlDialog msg = new HtmlDialog(npc.getObjectId());
                msg.setFile(player, "data/html/teleporter/castleteleporter-busy.htm");
                msg.replace("%npcname%", npc.getName());
                player.showHtml(msg);
                return false;
            } else if (!GameSettings.KARMA.get().usesGatekeepers() && (Karma.of(player) > 0)) {
                player.tell(ServerText.NOT_WELCOME_HERE);
                return false;
            } else if (CombatFlags.isHeldBy(player)) {
                player.tell(MessageKey.YOU_CANNOT_TELEPORT_WHILE_IN_POSSESSION_OF_A_WARD);
                return false;
            }
        }

        // Check if player should pay fee.
        if (shouldPayFee(player, loc)
                && !Items.chargeAll(
                        ItemProcessType.FEE,
                        player,
                        List.of(new ItemHolder(loc.getFeeId(), calculateFee(player, loc))),
                        npc)) {
            if (loc.getFeeId() == Inventory.ADENA_ID) {
                player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            } else {
                player.tell(ServerTextShown.builder(ServerText.NOT_ENOUGH_OF_ITEM)
                        .text(getItemName(loc.getFeeId()))
                        .build());
            }
            return false;
        }

        player.teleToLocation(loc);
        return true;
    }

    /**
     * Check if player have to play fee or not.
     * @param player player which request teleport
     * @param loc location where player should be teleported
     * @return {@code true} when all requirements are met otherwise {@code false}
     */
    private boolean shouldPayFee(Player player, TeleportLocation loc) {
        return !isNormalTeleport()
                || (((player.getLevel() > GameSettings.TELEPORT.get().freeUpToLevel())
                                || PlayerClasses.of(player).isSubclassInPlay())
                        && ((loc.getFeeId() != 0) && (loc.getFeeCount() > 0)));
    }

    /**
     * Calculate fee amount for requested teleport.<br>
     * For characters below level 40 teleport service is free.<br>
     * From 8.00 pm to 00.00 from Monday till Tuesday for all characters there's a 50% discount on teleportation services
     * @param player player which request teleport
     * @param loc location where player should be teleported
     * @return fee amount
     */
    private long calculateFee(Player player, TeleportLocation loc) {
        if (isNormalTeleport()) {
            if (!PlayerClasses.of(player).isSubclassInPlay()
                    && (player.getLevel() <= GameSettings.TELEPORT.get().freeUpToLevel())) {
                return 0;
            }

            final Calendar cal = ClockBridge.calendar();
            final int hour = cal.get(Calendar.HOUR_OF_DAY);
            final int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
            if ((hour >= 20) && ((dayOfWeek >= Calendar.MONDAY) && (dayOfWeek <= Calendar.TUESDAY))) {
                return loc.getFeeCount() / 2;
            }
        }

        return loc.getFeeCount();
    }

    private boolean isNormalTeleport() {
        return type == TeleportType.NORMAL;
    }

    /**
     * Check if teleport list is for noblesse or not.
     * @return {@code true} if is for noblesse otherwise {@code false}
     */
    public boolean isNoblesse() {
        return (type == TeleportType.NOBLES_ADENA) || (type == TeleportType.NOBLES_TOKEN);
    }

    /**
     * Gets name of specified item.
     * @param itemId template id of item
     * @return item name
     */
    private String getItemName(int itemId) {
        final ItemTemplate item = ItemData.getInstance().getTemplate(itemId);
        if (item != null) {
            return item.getName();
        }

        switch (itemId) {
            case -100: // PC_CAFE_POINTS
            {
                return "Player Commendation Points";
            }
            case -200: // CLAN_REPUTATION
            {
                return "Clan Reputation Points";
            }
            case -300: // FAME
            {
                return "Fame";
            }
        }

        return "Unknown item: " + itemId;
    }
}
