/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.communityboard.Memo;
import app.l2nx.highfive.communityboard.Memos;
import app.l2nx.highfive.communityboard.Memos.MemoPage;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.handler.IWriteBoardHandler;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.util.HtmlUtil;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;

/** The Memo tab: the list of the memos of an account, one memo, the forms that write and edit it. */
public class MemoBoard implements IWriteBoardHandler {
    private static final String[] COMMANDS = {"_bbsmemo"};
    private static final String PAGES = "data/html/CommunityBoard/memo/";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String CREATE = "Create";

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }

    @Override
    public boolean onCommand(String command, Player player) {
        final String[] parts = command.split(";");
        final String action = parts.length > 1 ? parts[1] : "list";
        final Memos memos = Memos.getInstance();
        switch (action) {
            case "list" -> {
                CommunityBoardHandler.getInstance().addBypass(player, "Memo", COMMANDS[0]);
                memos.list(player, parts.length > 2 ? Integer.parseInt(parts[2]) : 1, page -> show(player, page));
            }
            case "new" -> HtmlUtil.sendCBHtml(player, page(player, "new"), "");
            case "read" -> memos.find(player, Integer.parseInt(parts[2]), memo -> show(player, memo));
            case "edit" ->
                memos.find(
                        player,
                        Integer.parseInt(parts[2]),
                        memo -> memo.ifPresentOrElse(
                                found -> HtmlUtil.sendCBHtml(
                                        player,
                                        fill(page(player, "edit"), found),
                                        Objects.toString(found.content(), "")),
                                () -> show(player, memo)));
            case "delete" -> memos.delete(player, Integer.parseInt(parts[2]), page -> show(player, page));
            default -> {
                return false;
            }
        }
        return true;
    }

    /** "Write Memo Create _ Title Content Title" or "Write Memo Edit id Content Content Content". */
    @Override
    public boolean writeCommunityBoardCommand(
            Player player, String arg1, String arg2, String arg3, String arg4, String arg5) {
        final Memos memos = Memos.getInstance();
        if (!arg1.equals(CREATE)) {
            memos.edit(player, Integer.parseInt(arg2), arg3, memo -> show(player, memo));
        } else if (arg3.isBlank()) {
            player.tell(ScriptText.MEMO_NEEDS_TITLE);
        } else {
            memos.create(player, arg3, arg4, created -> {
                if (!created) {
                    player.tell(ServerTextShown.builder(ScriptText.MEMOS_FULL)
                            .number(Memos.MAX_PER_ACCOUNT)
                            .build());
                }
                onCommand(COMMANDS[0], player);
            });
        }
        return true;
    }

    private static void show(Player player, MemoPage memos) {
        final String row = page(player, "row");
        final StringBuilder rows = new StringBuilder();
        for (Memo memo : memos.memos()) {
            rows.append(fill(row, memo));
        }

        final StringBuilder pages = new StringBuilder();
        for (int i = 1; i <= memos.pages(); i++) {
            pages.append(
                    i == memos.page()
                            ? "<td> " + i + " </td>"
                            : "<td><a action=\"bypass _bbsmemo;list;" + i + "\"> " + i + " </a></td>");
        }
        CommunityBoardHandler.separateAndSend(
                page(player, "list").replace("%pages%", pages).replace("%rows%", rows), player);
    }

    /** A memo that is gone, deleted by another character of the account, leads back to the list. */
    private void show(Player player, Optional<Memo> memo) {
        memo.ifPresentOrElse(
                found -> CommunityBoardHandler.separateAndSend(fill(page(player, "read"), found), player),
                () -> onCommand(COMMANDS[0], player));
    }

    private static String fill(String page, Memo memo) {
        // In one pass: a title or a text may read "%text%" itself.
        return StringUtils.replaceEach(page, new String[] {"%id%", "%date%", "%title%", "%text%"}, new String[] {
            memo.id().toString(),
            DATE.format(memo.createdAt().atZone(ClockBridge.wallClock().getZone())),
            HtmlUtil.playerText(memo.title()),
            text(memo)
        });
    }

    private static String text(Memo memo) {
        return memo.content() == null
                ? ""
                : HtmlUtil.playerText(memo.content()).replace("\r\n", "\n").replace("\n", "<br1>");
    }

    private static String page(Player player, String name) {
        return HtmCache.getInstance().getHtm(player, PAGES + name + ".html");
    }
}
