/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.command;

import app.l2nx.engine.core.session.command.Command;

public record ShowQuestLog() implements Command {
    public static final ShowQuestLog INSTANCE = new ShowQuestLog();
}
