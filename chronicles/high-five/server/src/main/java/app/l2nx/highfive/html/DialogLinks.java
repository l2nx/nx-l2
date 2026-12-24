/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.html;

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.html.DialogAction.AdminCommand;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.html.DialogAction.LearnSkills;
import app.l2nx.highfive.html.DialogAction.ListPremiumItems;
import app.l2nx.highfive.html.DialogAction.ListQuests;
import app.l2nx.highfive.html.DialogAction.OpenBoardPage;
import app.l2nx.highfive.html.DialogAction.OpenMultisell;
import app.l2nx.highfive.html.DialogAction.OpenPage;
import app.l2nx.highfive.html.DialogAction.OpenShop;
import app.l2nx.highfive.html.DialogAction.OpenTalk;
import app.l2nx.highfive.html.DialogAction.TalkToScript;
import app.l2nx.highfive.html.DialogAction.Unparsed;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.math.NumberUtils;

/** The only place that reads the text of a link. */
public final class DialogLinks {
    // A link of an NPC page may name its NPC: npc_268435456_Chat 1.
    private static final Pattern NPC = Pattern.compile("npc_(\\d+)_", Pattern.CASE_INSENSITIVE);

    private static final Pattern BOARD = Pattern.compile("_bbs|_friend|_maillist", Pattern.CASE_INSENSITIVE);

    private DialogLinks() {}

    /** Never throws: what it does not understand is {@link Unparsed}. */
    public static DialogAction parse(String link) {
        final Matcher npc = NPC.matcher(link);
        final String command = npc.lookingAt() ? link.substring(npc.end()) : link;
        final CommandLine line = CommandLine.parse(command);
        if (line == null) {
            return new Unparsed(link);
        }

        final String name = line.name();
        final String rest = line.rest();
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "script" -> script(rest);
            case "chat" -> rest == null ? new OpenTalk(0) : numbered(link, line, OpenTalk::new);
            case "link" -> rest == null ? new Unparsed(link) : new OpenPage(rest);
            case "buy" -> numbered(link, line, OpenShop::new);
            case "multisell" -> numbered(link, line, list -> new OpenMultisell(list, false));
            case "exc_multisell" -> numbered(link, line, list -> new OpenMultisell(list, true));
            case "receivepremium" -> rest == null ? new ListPremiumItems() : new Unparsed(link);
            case "skilllist" -> rest == null ? new LearnSkills(null) : skillsOf(link, line);
            default -> {
                if (name.startsWith("admin_")) {
                    yield new AdminCommand(command);
                }
                yield BOARD.matcher(name).lookingAt() ? new OpenBoardPage(command.trim()) : new Unparsed(link);
            }
        };
    }

    /** @return the NPC the link names, 0 when it names none */
    static int npcHandle(String link) {
        final Matcher npc = NPC.matcher(link);
        return npc.lookingAt() ? NumberUtils.toInt(npc.group(1), 0) : 0;
    }

    private static DialogAction script(String rest) {
        if (rest == null) {
            return new ListQuests();
        }

        final CommandLine script = CommandLine.parse(rest);
        return script.rest() == null
                ? new TalkToScript(script.name())
                : FollowScriptLink.builder()
                        .script(script.name())
                        .event(script.rest())
                        .build();
    }

    private static DialogAction skillsOf(String link, CommandLine line) {
        final PlayerClass playerClass =
                PlayerClass.getPlayerClass(line.number(0).orElse(-1));
        return playerClass == null ? new Unparsed(link) : new LearnSkills(playerClass);
    }

    private static DialogAction numbered(String link, CommandLine line, IntFunction<DialogAction> action) {
        final OptionalInt number = line.number(0);
        return number.isPresent() && (line.arguments().size() == 1)
                ? action.apply(number.getAsInt())
                : new Unparsed(link);
    }
}
