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
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.block.Blocks;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.handler.IWriteBoardHandler;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Friends board. The friends picked for deletion travel in the bypasses of the page, so the board keeps no state; the
 * html action cache admits only the selections the server rendered.
 * @author Zoey76
 */
public class FriendsBoard implements IWriteBoardHandler {
    private static final String FRIEND_LIST = "_friendlist";
    private static final String SELECTION = FRIEND_LIST + "_";
    private static final String DELETE = "_frienddelete_";
    private static final String DELETE_ALL_CONFIRM = "_frienddeleteallconfirm_";
    private static final String DELETE_ALL = "_frienddeleteall_";
    private static final String BLOCK_LIST = "_friendblocklist";
    private static final String UNBLOCK_ALL_CONFIRM = "_friendblockdeleteallconfirm_";
    private static final String UNBLOCK_ALL = "_friendblockdeleteall_";
    private static final String[] COMMANDS = {
        FRIEND_LIST, DELETE, DELETE_ALL_CONFIRM, DELETE_ALL, BLOCK_LIST, UNBLOCK_ALL_CONFIRM, UNBLOCK_ALL
    };

    private static final String SELECTION_SEPARATOR = ",";
    // Every friend link carries the whole selection: with the client's 128 friends and 10-digit handles a page of 20
    // picked friends stays under 40000 characters, below the 3 x 16250 a board page can carry.
    private static final int MAX_SELECTION = 20;
    private static final String CONFIRM_BUTTON = "<button value=\"OK\" action=\"bypass %s\""
            + " back=\"l2ui_ct1.button.button_df_small_down\" width=\"70\" height=\"25\""
            + " fore=\"l2ui_ct1.button.button_df_small\">";

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }

    @Override
    public boolean onCommand(String command, Player player) {
        if (command.equals(FRIEND_LIST)) {
            showFriends(player, Set.of(), null);
        } else if (command.startsWith(SELECTION)) {
            showFriends(player, parseSelection(command.substring(SELECTION.length())), null);
        } else if (command.equals(DELETE_ALL_CONFIRM)) {
            showFriends(
                    player,
                    Set.of(),
                    "<br>Delete every friend from the friends list? " + CONFIRM_BUTTON.formatted(DELETE_ALL));
        } else if (command.equals(DELETE_ALL)) {
            FriendLists.of(player).forEach(friendId -> Friendships.getInstance().end(player, friendId));
            showFriends(player, Set.of(), null);
        } else if (command.startsWith(DELETE)) {
            for (int friendId : parseSelection(command.substring(DELETE.length()))) {
                if (FriendLists.isFriend(player, friendId)) {
                    Friendships.getInstance().end(player, friendId);
                }
            }
            showFriends(player, Set.of(), null);
        } else if (command.equals(BLOCK_LIST)) {
            showBlocked(player, null);
        } else if (command.equals(UNBLOCK_ALL_CONFIRM)) {
            showBlocked(
                    player,
                    "<br>Delete every character from the ignore list? " + CONFIRM_BUTTON.formatted(UNBLOCK_ALL));
        } else if (command.equals(UNBLOCK_ALL)) {
            BlockLists.of(player)
                    .forEach((int blockedId) -> Blocks.getInstance().unblock(player, blockedId));
            showBlocked(player, null);
        }

        return true;
    }

    /** "Write Block _ _ name name name": the client sends no form with a field in one of the first two places. */
    @Override
    public boolean writeCommunityBoardCommand(
            Player player, String arg1, String arg2, String arg3, String arg4, String arg5) {
        Blocks.getInstance().block(player, arg3);
        showBlocked(player, null);
        return true;
    }

    private static void showFriends(Player player, Set<Integer> picked, String message) {
        CommunityBoardHandler.getInstance().addBypass(player, "Friends List", FRIEND_LIST);
        final CharInfoTable names = CharInfoTable.getInstance();
        final Set<Integer> pickedFriends = picked.stream()
                .filter(friendId -> FriendLists.isFriend(player, friendId))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        // The link past the cap appends its friend last, so keeping the first ones refuses only that friend.
        final Set<Integer> selection =
                pickedFriends.stream().limit(MAX_SELECTION).collect(Collectors.toCollection(LinkedHashSet::new));
        final String shownMessage = pickedFriends.size() > MAX_SELECTION
                ? "<br>You can pick up to " + MAX_SELECTION + " friends at once."
                : message;
        final StringBuilder friends = new StringBuilder();
        final StringBuilder selected = new StringBuilder();
        for (int friendId : FriendLists.of(player)) {
            if (Friendships.getInstance().isEnding(player, friendId)) {
                continue;
            }
            final String name = names.getNameById(friendId);
            if (name == null) {
                continue;
            }

            final Set<Integer> next = new LinkedHashSet<>(selection);
            final StringBuilder target;
            if (selection.contains(friendId)) {
                next.remove(friendId);
                target = selected;
            } else {
                next.add(friendId);
                target = friends;
            }
            target.append("<a action=\"bypass ")
                    .append(next.isEmpty() ? FRIEND_LIST : SELECTION + joinSelection(next))
                    .append("\">")
                    .append(name)
                    .append("</a>&nbsp;&nbsp;");
        }

        final String html = HtmCache.getInstance()
                .getHtm(player, "data/html/CommunityBoard/friends_list.html")
                .replace("%friend_list%", friends)
                .replace("%selected_friend_list%", selected)
                .replace("%selected%", joinSelection(selection))
                .replace("%delete_all_msg%", shownMessage == null ? "" : shownMessage);
        CommunityBoardHandler.separateAndSend(html, player);
    }

    private static void showBlocked(Player player, String deleteAllMessage) {
        CommunityBoardHandler.getInstance().addBypass(player, "Ignore list", BLOCK_LIST);
        final CharInfoTable names = CharInfoTable.getInstance();
        final StringBuilder blocked = new StringBuilder();
        for (int blockedId : BlockLists.of(player)) {
            final String name = names.getNameById(blockedId);
            if (name != null) {
                blocked.append(name).append("&nbsp;&nbsp;");
            }
        }

        final String html = HtmCache.getInstance()
                .getHtm(player, "data/html/CommunityBoard/friends_block_list.html")
                .replace("%block_list%", blocked)
                .replace("%delete_all_msg%", deleteAllMessage == null ? "" : deleteAllMessage);
        CommunityBoardHandler.separateAndSend(html, player);
    }

    private static Set<Integer> parseSelection(String selection) {
        return Arrays.stream(selection.split(SELECTION_SEPARATOR))
                .filter(id -> !id.isEmpty())
                .map(Integer::valueOf)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static String joinSelection(Collection<Integer> selection) {
        return selection.stream().map(String::valueOf).collect(Collectors.joining(SELECTION_SEPARATOR));
    }
}
