/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import lombok.Builder;

/** What a link of a dialog page does, as data; the module that owns the meaning registers a {@link DialogActionHandler}. */
public sealed interface DialogAction {
    /** The quests and scripts this NPC offers. */
    record ListQuests() implements DialogAction {}

    record TalkToScript(String script) implements DialogAction {}

    @Builder(toBuilder = true)
    record FollowScriptLink(String script, String event) implements DialogAction {}

    /** @param page 0 is the first page of the NPC */
    record OpenTalk(int page) implements DialogAction {}

    /** @param path relative to {@code data/html} */
    record OpenPage(String path) implements DialogAction {}

    record OpenShop(int list) implements DialogAction {}

    /** @param onlyOwnItems whether only the lines are shown the player holds the first ingredient of */
    @Builder(toBuilder = true)
    record OpenMultisell(int list, boolean onlyOwnItems) implements DialogAction {}

    /** @param playerClass the class the player picked, on a server that teaches any class; {@code null} for none */
    record LearnSkills(PlayerClass playerClass) implements DialogAction {}

    /** The dimensional items that wait for the character. */
    record ListPremiumItems() implements DialogAction {}

    /** @param line with what the game master typed into it, as the client sent it */
    record AdminCommand(String line) implements DialogAction {}

    /** A page or a command of the community board. */
    record OpenBoardPage(String command) implements DialogAction {}

    /** A command that has no type yet. */
    record Unparsed(String command) implements DialogAction {}
}
