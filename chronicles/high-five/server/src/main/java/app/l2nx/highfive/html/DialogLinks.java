/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import app.l2nx.highfive.html.DialogAction.AdminCommand;
import app.l2nx.highfive.html.DialogAction.LearnSkills;
import app.l2nx.highfive.html.DialogAction.ListQuests;
import app.l2nx.highfive.html.DialogAction.OpenMultisell;
import app.l2nx.highfive.html.DialogAction.OpenPage;
import app.l2nx.highfive.html.DialogAction.OpenShop;
import app.l2nx.highfive.html.DialogAction.OpenTalk;
import app.l2nx.highfive.html.DialogAction.ScriptEvent;
import app.l2nx.highfive.html.DialogAction.TalkToScript;
import app.l2nx.highfive.html.DialogAction.Unparsed;
import java.util.Locale;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

/** The only place that reads the text of a link. */
public final class DialogLinks {
    // A link of an NPC page may name its NPC: npc_268435456_Chat 1.
    private static final Pattern NPC = Pattern.compile("npc_(\\d+)_", Pattern.CASE_INSENSITIVE);

    private DialogLinks() {}

    /** Never throws: what it does not understand is {@link Unparsed}. */
    public static DialogAction parse(String link) {
        final Matcher npc = NPC.matcher(link);
        final String command = npc.lookingAt() ? link.substring(npc.end()) : link;
        final String name = StringUtils.substringBefore(command, " ");
        final String rest = StringUtils.substringAfter(command, " ").trim();
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "script" -> script(rest);
            case "chat" -> rest.isEmpty() ? new OpenTalk(0) : numbered(link, rest, OpenTalk::new);
            case "link" -> rest.isEmpty() ? new Unparsed(link) : new OpenPage(rest);
            case "buy" -> numbered(link, rest, OpenShop::new);
            case "multisell" -> numbered(link, rest, list -> new OpenMultisell(list, false));
            case "exc_multisell" -> numbered(link, rest, list -> new OpenMultisell(list, true));
            case "skilllist" -> rest.isEmpty() ? new LearnSkills() : new Unparsed(link);
            default -> name.startsWith("admin_") ? new AdminCommand(command) : new Unparsed(link);
        };
    }

    /** @return the NPC the link names, 0 when it names none */
    static int npcHandle(String link) {
        final Matcher npc = NPC.matcher(link);
        return npc.lookingAt() ? NumberUtils.toInt(npc.group(1), 0) : 0;
    }

    private static DialogAction script(String rest) {
        if (rest.isEmpty()) {
            return new ListQuests();
        }

        final String script = StringUtils.substringBefore(rest, " ");
        final String event = StringUtils.substringAfter(rest, " ").trim();
        return event.isEmpty()
                ? new TalkToScript(script)
                : ScriptEvent.builder().script(script).event(event).build();
    }

    private static DialogAction numbered(String link, String number, IntFunction<DialogAction> action) {
        try {
            return action.apply(Integer.parseInt(number));
        } catch (NumberFormatException e) {
            return new Unparsed(link);
        }
    }
}
