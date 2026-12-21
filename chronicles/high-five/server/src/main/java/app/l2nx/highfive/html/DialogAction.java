/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import lombok.Builder;

/** What a link of a dialog page does, as data; the module that owns the meaning registers a {@link DialogActionHandler}. */
public sealed interface DialogAction {
    /** The quests and scripts this NPC offers. */
    record ListQuests() implements DialogAction {}

    record TalkToScript(String script) implements DialogAction {}

    @Builder(toBuilder = true)
    record ScriptEvent(String script, String event) implements DialogAction {}

    /** @param page 0 is the first page of the NPC */
    record OpenTalk(int page) implements DialogAction {}

    /** @param path relative to {@code data/html} */
    record OpenPage(String path) implements DialogAction {}

    record OpenShop(int list) implements DialogAction {}

    /** @param keepsEnchantment whether the bought item takes over the enchantment of the item given for it */
    @Builder(toBuilder = true)
    record OpenMultisell(int list, boolean keepsEnchantment) implements DialogAction {}

    /** The skills the NPC teaches. */
    record LearnSkills() implements DialogAction {}

    record AdminCommand(String line) implements DialogAction {}

    /** A command that has no type yet. */
    record Unparsed(String command) implements DialogAction {}
}
