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

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.handler.IWriteBoardHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.util.HtmlUtil;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

/**
 * Clan board.
 * @author Zoey76
 */
@Slf4j
public class ClanBoard implements IWriteBoardHandler {
    private static final String[] COMMANDS = {"_bbsclan", "_bbsclan_list", "_bbsclan_clanhome"};
    private static final int CLANS_PER_PAGE = 14;
    private static final int PAGES_AROUND = 5;
    private static final int MAX_FOUND = 20;
    private static final String FIND = "Find";
    private static final String BY_LEADER = "Ruler";

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }

    @Override
    public boolean onCommand(String command, Player player) {
        if (command.equals("_bbsclan")) {
            CommunityBoardHandler.getInstance().addBypass(player, "Clan", command);
            final Clan clan = player.getClan();
            if ((clan == null) || (clan.getLevel() < 2)) {
                clanList(player, 1);
            } else {
                clanHome(player);
            }
        } else if (command.startsWith("_bbsclan_clanlist")) {
            CommunityBoardHandler.getInstance().addBypass(player, "Clan List", command);
            if (command.equals("_bbsclan_clanlist")) {
                clanList(player, 1);
            } else if (command.startsWith("_bbsclan_clanlist;")) {
                try {
                    clanList(player, Integer.parseInt(command.split(";")[1]));
                } catch (Exception e) {
                    clanList(player, 1);
                    log.warn("{} send invalid clan list bypass {}!", player, command);
                }
            }
        } else if (command.startsWith("_bbsclan_clanhome")) {
            if (command.equals("_bbsclan_clanhome")) {
                CommunityBoardHandler.getInstance().addBypass(player, "Clan Home", command);
                clanHome(player);
            } else if (command.startsWith("_bbsclan_clanhome;")) {
                try {
                    clanHome(player, Integer.parseInt(command.split(";")[1]));
                } catch (Exception e) {
                    onCommand("_bbsclan_clanhome", player);
                    log.warn("{} send invalid clan home bypass {}!", player, command);
                }
            }
        } else if (command.startsWith("_bbsclan_clannotice_edit;")) {
            CommunityBoardHandler.getInstance().addBypass(player, "Clan Edit", command);
            clanNotice(player, player.getClanId());
        } else if (command.startsWith("_bbsclan_clannotice_enable")) {
            switchNotice(player, true);
            showNotice(player);
        } else if (command.startsWith("_bbsclan_clannotice_disable")) {
            switchNotice(player, false);
            showNotice(player);
        } else {
            CommunityBoardHandler.separateAndSend(
                    "<html><body><br><br><center>Command " + command
                            + " need development.</center><br><br></body></html>",
                    player);
        }

        return true;
    }

    // The board shows the switch to the leader only, but the bypass comes from the client.
    private static void switchNotice(Player player, boolean enabled) {
        final Clan clan = player.getClan();
        if ((clan == null) || !player.isClanLeader()) {
            log.warn("{} tried to switch a clan notice without leading the clan", player);
            return;
        }

        clan.setNoticeEnabled(enabled);
    }

    /** By the link of the clan page, or a favorite made of it would switch the notice each time. */
    private void showNotice(Player player) {
        onCommand("_bbsclan_clannotice_edit;" + player.getClanId() + ";cnotice", player);
    }

    private void clanNotice(Player player, int clanId) {
        final Clan cl = ClanTable.getInstance().getClan(clanId);
        if (cl == null) {
            onCommand("_bbsclan_clanlist", player);
        } else {
            if (cl.getLevel() < 2) {
                player.tell(
                        MessageKey
                                .THERE_ARE_NO_COMMUNITIES_IN_MY_CLAN_CLAN_COMMUNITIES_ARE_ALLOWED_FOR_CLANS_WITH_SKILL_LEVELS_OF_2_AND_HIGHER);
                onCommand("_bbsclan_clanlist", player);
            } else {
                final StringBuilder html = new StringBuilder(2048);
                html.append("<html><body><br><br><table border=0 width=610><tr><td width=10></td><td width=600"
                        + " align=left><a action=\"bypass _bbshome\">HOME</a> &gt; <a action=\"bypass"
                        + " _bbsclan_clanlist\"> CLAN COMMUNITY </a>  &gt; <a action=\"bypass _bbsclan_clanhome;");
                html.append(clanId);
                html.append("\"> &amp;$802; </a></td></tr></table>");
                if (player.isClanLeader()) {
                    html.append("<br><br><center><table width=610 border=0 cellspacing=0 cellpadding=0><tr><td"
                            + " fixwidth=610><font color=\"AAAAAA\">The Clan Notice function allows the clan"
                            + " leader to send messages through a pop-up window to clan members at login.</font>"
                            + " </td></tr><tr><td height=20></td></tr>");
                    final Clan clan = player.getClan();
                    if (clan.isNoticeEnabled()) {
                        html.append("<tr><td fixwidth=610> Clan Notice"
                                + " Function:&nbsp;&nbsp;&nbsp;on&nbsp;&nbsp;&nbsp;/&nbsp;&nbsp;&nbsp;<a"
                                + " action=\"bypass _bbsclan_clannotice_disable\">off</a>");
                    } else {
                        html.append("<tr><td fixwidth=610> Clan Notice Function:&nbsp;&nbsp;&nbsp;<a action=\"bypass"
                                + " _bbsclan_clannotice_enable\">on</a>&nbsp;&nbsp;&nbsp;/&nbsp;&nbsp;&nbsp;off");
                    }

                    html.append(
                            "</td></tr></table><img src=\"L2UI.Squaregray\" width=\"610\" height=\"1\"><br> <br><table"
                                    + " width=610 border=0 cellspacing=2 cellpadding=0><tr><td>Edit Notice:"
                                    + " </td></tr><tr><td height=5></td></tr><tr><td><MultiEdit var =\"Content\" width=610"
                                    + " height=100></td></tr></table><br><table width=610 border=0 cellspacing=0"
                                    + " cellpadding=0><tr><td height=5></td></tr><tr><td align=center FIXWIDTH=65><button"
                                    + " value=\"&$140;\" action=\"Write Notice Set _ Content Content Content\""
                                    + " back=\"l2ui_ch3.smallbutton2_down\" width=65 height=20"
                                    + " fore=\"l2ui_ch3.smallbutton2\" ></td><td align=center FIXWIDTH=45></td><td"
                                    + " align=center FIXWIDTH=500></td></tr></table></center></body></html>");
                    HtmlUtil.sendCBHtml(player, html.toString(), Objects.toString(clan.getNotice(), ""));
                } else {
                    html.append("<img src=\"L2UI.squareblank\" width=\"1\" height=\"10\"><center><table border=0"
                            + " cellspacing=0 cellpadding=0><tr><td>You are not your clan's leader, and therefore"
                            + " cannot change the clan notice</td></tr></table>");
                    final Clan clan = player.getClan();
                    if (clan.isNoticeEnabled()) {
                        html.append("<table border=0 cellspacing=0 cellpadding=0><tr><td>The current clan"
                                + " notice:</td></tr><tr><td fixwidth=5></td><td FIXWIDTH=600 align=left>"
                                + Objects.toString(HtmlUtil.playerText(clan.getNotice()), "")
                                + "</td><td fixqqwidth=5></td></tr></table>");
                    }
                    html.append("</center></body></html>");
                    CommunityBoardHandler.separateAndSend(html.toString(), player);
                }
            }
        }
    }

    private void clanList(Player player, int askedPage) {
        final List<Clan> clans = ClanTable.getInstance().getClans();
        final int pages = Math.max(1, HtmlUtil.countPageNumber(clans.size(), CLANS_PER_PAGE));
        final int page = Math.clamp(askedPage, 1, pages);

        final StringBuilder html = new StringBuilder(8192);
        appendListHeader(html, player);
        clans.stream()
                .skip((long) CLANS_PER_PAGE * (page - 1))
                .limit(CLANS_PER_PAGE)
                .forEach(clan -> appendClan(html, clan));
        appendPages(html, page, pages);
        appendSearch(html);
        CommunityBoardHandler.separateAndSend(html.toString(), player);
    }

    private void findClans(Player player, String text, boolean byLeader) {
        final String wanted = StringUtils.trimToNull(text);
        if (wanted == null) {
            clanList(player, 1);
            return;
        }

        final List<Clan> found = ClanTable.getInstance().getClans().stream()
                .filter(clan ->
                        StringUtils.containsIgnoreCase(byLeader ? clan.getLeaderName() : clan.getName(), wanted))
                .limit(MAX_FOUND)
                .toList();

        final StringBuilder html = new StringBuilder(8192);
        appendListHeader(html, player);
        if (found.isEmpty()) {
            html.append("<br><center>No clan was found.</center><br>");
        }
        found.forEach(clan -> appendClan(html, clan));
        if (found.size() == MAX_FOUND) {
            html.append("<br><center>The search shows at most " + MAX_FOUND + " clans.</center><br>");
        }
        appendSearch(html);
        CommunityBoardHandler.separateAndSend(html.toString(), player);
    }

    private static void appendListHeader(StringBuilder html, Player player) {
        html.append("<html><body><br><br><center><br1><br1><table border=0 cellspacing=0 cellpadding=0><tr><td"
                + " FIXWIDTH=15>&nbsp;</td><td width=610 height=30 align=left><a action=\"bypass"
                + " _bbshome\">HOME</a> &nbsp;&gt;<a action=\"bypass _bbsclan_clanlist\"> CLAN COMMUNITY"
                + " </a></td></tr></table><table border=0 cellspacing=0 cellpadding=0 width=610"
                + " bgcolor=434343><tr><td height=10></td></tr><tr><td fixWIDTH=5></td><td fixWIDTH=600><a"
                + " action=\"bypass _bbsclan_clanhome;");
        html.append(player.getClan() != null ? player.getClan().getId() : 0);
        html.append("\">[GO TO MY CLAN]</a>&nbsp;&nbsp;</td><td fixWIDTH=5></td></tr><tr><td"
                + " height=10></td></tr></table><br><table border=0 cellspacing=0 cellpadding=2 bgcolor=5A5A5A"
                + " width=610><tr><td FIXWIDTH=5></td><td FIXWIDTH=200 align=center>CLAN NAME</td><td FIXWIDTH=200"
                + " align=center>CLAN LEADER</td><td FIXWIDTH=100 align=center>CLAN LEVEL</td><td FIXWIDTH=100"
                + " align=center>CLAN MEMBERS</td><td FIXWIDTH=5></td></tr></table><img src=\"L2UI.Squareblank\""
                + " width=\"1\" height=\"5\">");
    }

    private static void appendClan(StringBuilder html, Clan clan) {
        html.append("<img src=\"L2UI.SquareBlank\" width=\"610\" height=\"3\"><table border=0 cellspacing=0"
                + " cellpadding=0 width=610><tr> <td FIXWIDTH=5></td><td FIXWIDTH=200 align=center><a"
                + " action=\"bypass _bbsclan_clanhome;");
        html.append(clan.getId());
        html.append("\">");
        html.append(clan.getName());
        html.append("</a></td><td FIXWIDTH=200 align=center>");
        html.append(Objects.toString(clan.getLeaderName(), ""));
        html.append("</td><td FIXWIDTH=100 align=center>");
        html.append(clan.getLevel());
        html.append("</td><td FIXWIDTH=100 align=center>");
        html.append(clan.getMembersCount());
        html.append("</td><td FIXWIDTH=5></td></tr><tr><td height=5></td></tr></table><img"
                + " src=\"L2UI.SquareBlank\" width=\"610\" height=\"3\"><img src=\"L2UI.SquareGray\""
                + " width=\"610\" height=\"1\">");
    }

    private static void appendPages(StringBuilder html, int page, int pages) {
        html.append("<img src=\"L2UI.SquareBlank\" width=\"610\" height=\"2\"><table cellpadding=0 cellspacing=2"
                + " border=0><tr>");
        appendArrow(html, "prev1", page - 1, page > 1);
        for (int i = Math.max(1, page - PAGES_AROUND); i <= Math.min(pages, page + PAGES_AROUND); i++) {
            if (i == page) {
                html.append("<td> ").append(i).append(" </td>");
            } else {
                html.append("<td><a action=\"bypass _bbsclan_clanlist;")
                        .append(i)
                        .append("\"> ")
                        .append(i)
                        .append(" </a></td>");
            }
        }
        appendArrow(html, "next1", page + 1, page < pages);
        html.append("</tr></table>");
    }

    private static void appendArrow(StringBuilder html, String image, int page, boolean works) {
        html.append("<td><button action=\"")
                .append(works ? "bypass _bbsclan_clanlist;" + page : "")
                .append("\" back=\"l2ui_ch3.")
                .append(image)
                .append("_down\" fore=\"l2ui_ch3.")
                .append(image)
                .append("\" width=16 height=16 ></td>");
    }

    private static void appendSearch(StringBuilder html) {
        html.append("<table border=0 cellspacing=0 cellpadding=0><tr><td width=610><img src=\"sek.cbui141\""
                + " width=\"610\" height=\"1\"></td></tr></table><table border=0><tr><td><combobox width=65"
                + " var=keyword list=\"Name;" + BY_LEADER + "\"></td><td><edit var = \"Search\" width=130 height=11"
                + " length=\"16\"></td><td><button value=\"&$420;\" action=\"Write Clan " + FIND
                + " _ Search keyword keyword\" back=\"l2ui_ch3.smallbutton2_down\" width=65 height=20"
                + " fore=\"l2ui_ch3.smallbutton2\"> </td> </tr></table><br><br></center></body></html>");
    }

    private void clanHome(Player player) {
        final Clan clan = player.getClan();
        if (clan == null) {
            clanList(player, 1);
            return;
        }

        clanHome(player, clan);
    }

    private void clanHome(Player player, int clanId) {
        final Clan clan = ClanTable.getInstance().getClan(clanId);
        if (clan != null) {
            CommunityBoardHandler.getInstance()
                    .addBypass(player, "Clan Home> " + clan.getName(), "_bbsclan_clanhome;" + clanId);
        }

        clanHome(player, clan);
    }

    /** @param cl {@code null} for one that is gone, or of a player without a clan */
    private void clanHome(Player player, @Nullable Clan cl) {
        if (cl == null) {
            onCommand("_bbsclan_clanlist", player);
        } else {
            if (cl.getLevel() < 2) {
                player.tell(
                        MessageKey
                                .THERE_ARE_NO_COMMUNITIES_IN_MY_CLAN_CLAN_COMMUNITIES_ARE_ALLOWED_FOR_CLANS_WITH_SKILL_LEVELS_OF_2_AND_HIGHER);
                onCommand("_bbsclan_clanlist", player);
            } else {
                final String html = Arrays.asList(
                                "<html><body><center><br><br><br1><br1><table border=0 cellspacing=0"
                                        + " cellpadding=0><tr><td FIXWIDTH=15>&nbsp;</td><td width=610 height=30"
                                        + " align=left><a action=\"bypass _bbshome\">HOME</a> &nbsp;&gt; <a"
                                        + " action=\"bypass _bbsclan_clanlist\"> CLAN COMMUNITY </a> &nbsp;&gt; <a"
                                        + " action=\"bypass _bbsclan_clanhome;",
                                String.valueOf(cl.getId()),
                                "\"> &amp;$802; </a></td></tr></table><table border=0 cellspacing=0 cellpadding=0"
                                        + " width=610 bgcolor=434343><tr><td height=10></td></tr><tr><td"
                                        + " fixWIDTH=5></td><td fixwidth=600><a action=\"bypass _bbsclan_clannotice_edit;",
                                String.valueOf(cl.getId()),
                                ";cnotice\">[CLAN NOTICE]</a>&nbsp;&nbsp;</td><td fixWIDTH=5></td></tr><tr><td"
                                        + " height=10></td></tr></table><table border=0 cellspacing=0 cellpadding=0"
                                        + " width=610><tr><td height=10></td></tr><tr><td fixWIDTH=5></td><td fixwidth=290"
                                        + " valign=top></td><td fixWIDTH=5></td><td fixWIDTH=5 align=center"
                                        + " valign=top><img src=\"l2ui.squaregray\" width=2  height=128></td><td"
                                        + " fixWIDTH=5></td><td fixwidth=295><table border=0 cellspacing=0 cellpadding=0"
                                        + " width=295><tr><td fixWIDTH=100 align=left>CLAN NAME</td><td fixWIDTH=195"
                                        + " align=left>",
                                cl.getName(),
                                "</td></tr><tr><td height=7></td></tr><tr><td fixWIDTH=100 align=left>CLAN"
                                        + " LEVEL</td><td fixWIDTH=195 align=left height=16>",
                                String.valueOf(cl.getLevel()),
                                "</td></tr><tr><td height=7></td></tr><tr><td fixWIDTH=100 align=left>CLAN"
                                        + " MEMBERS</td><td fixWIDTH=195 align=left height=16>",
                                String.valueOf(cl.getMembersCount()),
                                "</td></tr><tr><td height=7></td></tr><tr><td fixWIDTH=100 align=left>CLAN"
                                        + " LEADER</td><td fixWIDTH=195 align=left height=16>",
                                Objects.toString(cl.getLeaderName(), ""),
                                "</td></tr><tr><td height=7></td></tr>" +

                                        // ADMINISTRATOR ??
                                        /*
                                         * html.append("<tr>"); html.append("<td fixWIDTH=100 align=left>ADMINISTRATOR</td>"); html.append("<td fixWIDTH=195 align=left height=16>"+cl.getLeaderName()+"</td>"); html.append("</tr>");
                                         */
                                        "<tr><td height=7></td></tr><tr><td fixWIDTH=100 align=left>ALLIANCE</td><td"
                                        + " fixWIDTH=195 align=left height=16>",
                                (cl.getAllyName() != null) ? cl.getAllyName() : "",
                                "</td></tr></table></td><td fixWIDTH=5></td></tr><tr><td height=10></td></tr></table>"
                                        +
                                        // TODO: the BB for clan :)
                                        // html.append("<table border=0 cellspacing=0 cellpadding=0 width=610
                                        // bgcolor=333333>");
                                        "<img src=\"L2UI.squareblank\" width=\"1\" height=\"5\"><img"
                                        + " src=\"L2UI.squaregray\" width=\"610\" height=\"1\"><br></center><br>"
                                        + " <br></body></html>")
                        .stream()
                        .collect(Collectors.joining());
                CommunityBoardHandler.separateAndSend(html, player);
            }
        }
    }

    @Override
    public boolean writeCommunityBoardCommand(
            Player player, String arg1, String arg2, String arg3, String arg4, String arg5) {
        // "Write Clan Find _ Search keyword keyword" or "Write Notice Set _ Content Content Content"
        if (arg1.equals(FIND)) {
            findClans(player, arg3, BY_LEADER.equals(arg4));
            return true;
        }

        final Clan clan = player.getClan();
        if ((clan != null) && player.isClanLeader()) {
            clan.setNotice(arg3);
            player.tell(MessageKey.YOUR_CLAN_NOTICE_HAS_BEEN_SAVED);
        }

        return true;
    }
}
