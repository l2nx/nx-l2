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

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.util.HtmlUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringTokenizer;

/**
 * @author CostyKiller
 */
public class AdminSearch implements IAdminCommandHandler {
    private static final int PAGE_LIMIT = 15;

    private static final String[] ADMIN_COMMANDS = {"admin_search"};

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.startsWith("admin_search")) {
            final StringTokenizer st = new StringTokenizer(command, " ");
            st.nextToken();
            if (!st.hasMoreTokens()) {
                final HtmlDialog html = new HtmlDialog(0);
                html.setFile(activeChar, "data/html/admin/search.htm");
                html.replace("%items%", "");
                html.replace("%pages%", "");
                activeChar.showHtml(html);
            } else {
                final String item = st.nextToken();
                int page = 1;
                if (st.hasMoreTokens()) {
                    try {
                        page = Integer.parseInt(st.nextToken());
                    } catch (NumberFormatException e) {
                        page = 1;
                    }
                }

                results(activeChar, item, page);
            }
        }

        return true;
    }

    private void results(Player player, String text, int page) {
        final HtmlDialog html = new HtmlDialog(0);
        html.setFile(player, "data/html/admin/search.htm");

        List<ItemTemplate> items = new ArrayList<>();
        for (ItemTemplate itemName : ItemData.getInstance().getAllItems()) {
            if ((itemName != null)
                    && itemName.getName().toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT))) {
                items.add(itemName);
            }
        }

        if (items.isEmpty()) {
            html.replace("%items%", "<tr><td>No items found with word " + text + ".</td></tr>");
            html.replace("%pages%", "");
            player.showHtml(html);
            return;
        }

        final int max = Math.min(100, HtmlUtil.countPageNumber(items.size(), PAGE_LIMIT));
        items = items.subList((page - 1) * PAGE_LIMIT, Math.min(page * PAGE_LIMIT, items.size()));

        final StringBuilder sb = new StringBuilder();
        for (ItemTemplate item : items) {
            sb.append("<tr><td align=center><button value=\\\"Add\\\" action=\\\"bypass admin_create_item ") //
                    .append(item.getId()) //
                    .append(
                            "\" width=32 height=22 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\"></td><td><img src=\\\"") //
                    .append(item.getIcon()) //
                    .append("\" width=32 height=32></td><td>") //
                    .append(item.getDisplayId()) //
                    .append("</td><td>") //
                    .append(
                            item.isStackable()
                                    ? "<font name=\"hs8\" color=008000 size=-1>ST</font>"
                                    : "<font name=\"hs8\" color=ff0000 size=-1>ST</font>") //
                    .append("</td><td align=center>") //
                    .append(getItemGrade(item)) //
                    .append("</td><td>") //
                    .append(getFontedWord(text, item.getName())) //
                    .append("</td></tr>");
        }

        html.replace("%items%", sb.toString());

        sb.setLength(0);
        for (int i = 0; i < max; i++) {
            final int pagenr = i + 1;
            if (page == pagenr) {
                sb.append(pagenr).append("&nbsp;");
            } else {
                sb.append("<a action=\"bypass -h admin_search ")
                        .append(text)
                        .append(' ')
                        .append(pagenr)
                        .append("\">")
                        .append(pagenr)
                        .append("</a>&nbsp;");
            }
        }

        html.replace("%pages%", sb.toString());
        player.showHtml(html);
    }

    private String getItemGrade(ItemTemplate item) {
        switch (item.getCrystalType()) {
            case NONE: {
                return "<font name=\"hs8\" color=ae9977 size=-1>NG</font>";
            }
            case D: {
                return "<font name=\\\"hs8\\\" color=ae9977 size=-1>D</font>";
            }
            case C: {
                return "<font name=\\\"hs8\\\" color=ae9977 size=-1>C</font>";
            }
            case B: {
                return "<font name=\\\"hs8\\\" color=ae9977 size=-1>B</font>";
            }
            case A: {
                return "<font name=\\\"hs8\\\" color=ae9977 size=-1>A</font>";
            }
            case S: {
                return "<font name=\\\"hs8\\\" color=ae9977 size=-1>S</font>";
            }
            case S80: {
                return "<font name=\\\"hs8\\\" color=ae9977 size=-1>S80</font>";
            }
            case S84: {
                return "<font name=\\\"hs8\\\" color=ae9977 size=-1>S84</font>";
            }
            default: {
                return String.valueOf(item.getItemGrade());
            }
        }
    }

    private String getFontedWord(String text, String name) {
        final int position = name.toLowerCase(Locale.ROOT).indexOf(text.toLowerCase(Locale.ROOT));
        final StringBuilder str = new StringBuilder(name);
        final String font = "<font color=\"LEVEL\">";
        str.insert(position, font);
        str.insert(position + (font.length() + text.length()), "</font>");
        return str.toString();
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
