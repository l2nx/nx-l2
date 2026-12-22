/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.communityboard.BoardFavorite;
import app.l2nx.highfive.communityboard.BoardFavorites;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.handler.IParseBoardHandler;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.scripts.ScriptText;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * Favorite board.
 * @author Zoey76
 */
@Slf4j
public class FavoriteBoard implements IParseBoardHandler {
    private static final DateTimeFormatter FAVORITE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String[] COMMANDS = {"_bbsgetfav", "bbs_add_fav", "_bbsdelfav_"};

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }

    @Override
    public boolean onCommand(String command, Player player) {
        // None of this commands can be added to favorites.
        if (command.startsWith("_bbsgetfav")) {
            BoardFavorites.getInstance().list(player, favorites -> show(player, favorites));
        } else if (command.startsWith("bbs_add_fav")) {
            final String bypass = CommunityBoardHandler.getInstance().removeBypass(player);
            if (bypass != null) {
                final String[] parts = bypass.split("&", 2);
                if (parts.length != 2) {
                    log.warn("Couldn't add favorite link, {} it's not a valid bypass!", bypass);
                    return false;
                }

                final String title = parts[0].trim();
                final String link = parts[1].trim();
                if (title.isEmpty() || link.isEmpty()) {
                    log.warn("Couldn't add favorite link, {} has no title or no bypass!", bypass);
                    return false;
                }

                BoardFavorites.getInstance().add(player, title, link, added -> {
                    if (!added) {
                        player.tell(ServerTextShown.builder(ScriptText.FAVORITES_FULL)
                                .number(BoardFavorites.MAX_PER_CHARACTER)
                                .build());
                    }
                    onCommand("_bbsgetfav", player);
                });
            }
        } else if (command.startsWith("_bbsdelfav_")) {
            final String favId = command.replace("_bbsdelfav_", "");
            final int favoriteId;
            try {
                favoriteId = Integer.parseInt(favId);
            } catch (NumberFormatException e) {
                log.warn("Couldn't delete favorite link, {} it's not a valid ID!", favId);
                return false;
            }

            BoardFavorites.getInstance().delete(player, favoriteId, favorites -> show(player, favorites));
        }

        return true;
    }

    private static void show(Player player, List<BoardFavorite> favorites) {
        final String list = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/favorite_list.html");
        final StringBuilder links = new StringBuilder();
        for (BoardFavorite favorite : favorites) {
            links.append(list.replace("%fav_bypass%", favorite.bypass())
                    .replace("%fav_title%", favorite.title())
                    .replace(
                            "%fav_add_date%",
                            FAVORITE_FORMAT.format(favorite.addedAt()
                                    .atZone(ClockBridge.wallClock().getZone())))
                    .replace("%fav_id%", Integer.toString(favorite.id())));
        }

        final String html = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/favorite.html");
        CommunityBoardHandler.separateAndSend(html.replace("%fav_list%", links), player);
    }
}
