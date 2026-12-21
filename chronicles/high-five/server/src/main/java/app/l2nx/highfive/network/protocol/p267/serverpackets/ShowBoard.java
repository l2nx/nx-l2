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
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import java.util.List;

public class ShowBoard extends ServerPacket {
    /**
     * The bypasses of the board's own buttons, in the client's slot order. The client sends them with no board html,
     * so they are the only board bypasses the html action cache cannot hold.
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

    private final String content;
    private int showBoard = 1; // 1 show, 0 hide

    public ShowBoard(String htmlCode, String id) {
        content = id + "\u0008" + htmlCode;
    }

    public ShowBoard(List<String> arg) {
        final StringBuilder builder = new StringBuilder(256).append("1002\u0008");
        for (String str : arg) {
            builder.append(str).append("\u0008");
        }

        content = builder.toString();
    }

    /**
     * Hides the community board
     */
    public ShowBoard() {
        showBoard = 0;
        content = "";
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.SHOW_BOARD.writeId(this, buffer);
        buffer.writeByte(showBoard); // c4 1 to show community 00 to hide
        for (String tab : TABS) {
            buffer.writeString("bypass " + tab);
        }
        buffer.writeString(content);
    }
}
