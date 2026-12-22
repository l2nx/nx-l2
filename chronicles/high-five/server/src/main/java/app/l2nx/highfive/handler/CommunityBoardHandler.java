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
package app.l2nx.highfive.handler;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.ClientCommand;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.HtmlUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/**
 * Community Board handler.
 * @author Zoey76
 */
@Slf4j
@SingleWriter
public class CommunityBoardHandler implements IHandler<IParseBoardHandler, String> {
    /**
     * What the board packet names for the buttons of the window, in the client's slot order; the client has a text of
     * its own for some of them ({@link ClientCommand.OpenBoard}).
     */
    public static final List<String> TABS = List.of(
            "_bbshome", // top
            "_bbsgetfav", // favorite
            "_bbsloc", // region
            "_bbsclan", // clan
            "_bbsmemo", // memo
            "_maillist", // mail
            "_friendlist", // friends
            "bbs_add_fav"); // add favorite

    /** The registered handlers. */
    private final Map<String, IParseBoardHandler> datatable = new HashMap<>();
    /** The bypasses used by the players. */
    private final Map<Integer, String> bypasses = new HashMap<>();

    protected CommunityBoardHandler() {
        // Prevent external initialization.
    }

    @Override
    public void registerHandler(IParseBoardHandler handler) {
        WorldPartition.assertOwner();
        ScriptManager.getInstance().checkNotStaging("A handler registration");
        for (String cmd : handler.getCommandList()) {
            datatable.put(cmd.toLowerCase(), handler);
        }
    }

    @Override
    public void removeHandler(IParseBoardHandler handler) {
        WorldPartition.assertOwner();
        for (String cmd : handler.getCommandList()) {
            datatable.remove(cmd.toLowerCase());
        }
    }

    @Override
    public IParseBoardHandler getHandler(String cmd) {
        WorldPartition.assertOwner();
        for (IParseBoardHandler cb : datatable.values()) {
            for (String command : cb.getCommandList()) {
                if (cmd.toLowerCase().startsWith(command.toLowerCase())) {
                    return cb;
                }
            }
        }

        return null;
    }

    @Override
    public int size() {
        WorldPartition.assertOwner();
        return datatable.size();
    }

    /**
     * Verifies if the string is a registered community board command.
     * @param cmd the command to verify
     * @return {@code true} if the command has been registered, {@code false} otherwise
     */
    public boolean isCommunityBoardCommand(String cmd) {
        WorldPartition.assertOwner();
        return getHandler(cmd) != null;
    }

    /**
     * Parses a community board command.
     * @param command the command
     * @param player the player
     */
    public void handleParseCommand(String command, Player player) {
        WorldPartition.assertOwner();
        if (player == null) {
            return;
        }

        if (!GeneralConfig.ENABLE_COMMUNITY_BOARD) {
            player.sendPacket(SystemMessageId.THE_COMMUNITY_SERVER_IS_CURRENTLY_OFFLINE);
            return;
        }

        final IParseBoardHandler cb = getHandler(command);
        if (cb == null) {
            log.warn("Couldn't find parse handler for command {}!", command);
            return;
        }

        cb.onCommand(command, player);
    }

    /**
     * Writes a command into the client.
     * @param player the player
     * @param url the command URL
     * @param arg1 the first argument
     * @param arg2 the second argument
     * @param arg3 the third argument
     * @param arg4 the fourth argument
     * @param arg5 the fifth argument
     */
    public void handleWriteCommand(
            Player player, String url, String arg1, String arg2, String arg3, String arg4, String arg5) {
        WorldPartition.assertOwner();
        if (player == null) {
            return;
        }

        if (!GeneralConfig.ENABLE_COMMUNITY_BOARD) {
            player.sendPacket(SystemMessageId.THE_COMMUNITY_SERVER_IS_CURRENTLY_OFFLINE);
            return;
        }

        String cmd = "";
        switch (url) {
            case "Topic": {
                cmd = "_bbstop";
                break;
            }
            case "Post": {
                cmd = "_bbspos"; // TODO: Implement.
                break;
            }
            case "Region": {
                cmd = "_bbsloc";
                break;
            }
            case "Clan", "Notice": {
                cmd = "_bbsclan";
                break;
            }
            case "Block": {
                cmd = "_friendblocklist";
                break;
            }
            default: {
                separateAndSend(
                        "<html><body><br><br><center>The command: " + HtmlUtil.playerText(url)
                                + " is not implemented yet.</center><br><br></body></html>",
                        player);
                return;
            }
        }

        final IParseBoardHandler cb = getHandler(cmd);
        if (cb == null) {
            log.warn("Couldn't find write handler for command {}!", cmd);
            return;
        }

        if (!(cb instanceof IWriteBoardHandler)) {
            log.warn("Doesn't implement write!");
            return;
        }

        ((IWriteBoardHandler) cb).writeCommunityBoardCommand(player, arg1, arg2, arg3, arg4, arg5);
    }

    /**
     * Sets the last bypass used by the player.
     * @param player the player
     * @param title the title
     * @param bypass the bypass
     */
    public void addBypass(Player player, String title, String bypass) {
        WorldPartition.assertOwner();
        bypasses.put(player.getObjectId(), title + "&" + bypass);
    }

    /**
     * Removes the last bypass used by the player.
     * @param player the player
     * @return the last bypass used
     */
    public String removeBypass(Player player) {
        WorldPartition.assertOwner();
        return bypasses.remove(player.getObjectId());
    }

    /**
     * Separates and send an HTML into multiple packets, to display into the community board.<br>
     * The limit is 16383 characters.
     * @param html the HTML to send
     * @param player the player
     */
    public static void separateAndSend(String html, Player player) {
        WorldPartition.assertOwner();
        HtmlUtil.sendCBHtml(player, html);
    }

    public static CommunityBoardHandler getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final CommunityBoardHandler INSTANCE = new CommunityBoardHandler();
    }
}
