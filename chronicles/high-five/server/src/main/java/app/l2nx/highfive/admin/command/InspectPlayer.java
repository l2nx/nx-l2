/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin.command;

import app.l2nx.engine.core.session.command.Command;

/** @param name of a player; of a clan too, for its warehouse */
public record InspectPlayer(String name, Subject subject) implements Command {
    public enum Subject {
        STATE,
        CLAN,
        SKILLS,
        QUESTS,
        INVENTORY,
        WAREHOUSE
    }
}
