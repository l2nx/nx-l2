/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns.command;

import app.l2nx.engine.core.session.command.Command;

public record ShowSevenSigns(Page page) implements Command {
    /** In the order of the window. */
    public enum Page {
        STANDINGS,
        FESTIVALS,
        SEALS,
        FORECAST
    }
}
