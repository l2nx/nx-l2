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
package app.l2nx.highfive.communitybbs.Manager;

import app.l2nx.highfive.communitybbs.BB.Forum;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowBoard;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public abstract class BaseBBSManager {
    public abstract void parsecmd(String command, Player player);

    public abstract void parsewrite(String ar1, String ar2, String ar3, String ar4, String ar5, Player player);

    /**
     * The forum id comes from the client, and the board serves memo forums only, each to its own account.
     *
     * @return the forum, {@code null} when it does not exist or is not the player's memo forum
     */
    protected Forum ownMemoForum(int forumId, Player player) {
        final Forum forum = ForumsBBSManager.getInstance().getForumByID(forumId);
        if ((forum != null) && !forum.isMemoOf(player.getAccountId())) {
            log.warn("{} asked for forum {}, which is not their memo forum", player, forumId);
            return null;
        }

        return forum;
    }

    /**
     * @param html
     * @param acha
     */
    protected void send1001(String html, Player acha) {
        if (html.length() < 8192) {
            acha.sendPacket(new ShowBoard(html, "1001"));
        }
    }

    /**
     * @param acha
     */
    protected void send1002(Player acha) {
        send1002(acha, " ", " ", "0");
    }

    /**
     * @param player
     * @param string
     * @param string2
     * @param string3
     */
    protected void send1002(Player player, String string, String string2, String string3) {
        final List<String> arg = new ArrayList<>(20);
        arg.add("0");
        arg.add("0");
        arg.add("0");
        arg.add("0");
        arg.add("0");
        arg.add("0");
        arg.add(player.getName());
        arg.add(Integer.toString(player.getObjectId()));
        arg.add(player.getAccountName());
        arg.add("9");
        arg.add(string2); // subject?
        arg.add(string2); // subject?
        arg.add(string); // text
        arg.add(string3); // date?
        arg.add(string3); // date?
        arg.add("0");
        arg.add("0");
        player.sendPacket(new ShowBoard(arg));
    }
}
