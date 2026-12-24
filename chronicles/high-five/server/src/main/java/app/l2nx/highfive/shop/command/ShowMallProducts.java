/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.Command;

public record ShowMallProducts() implements Command {
    public static final ShowMallProducts INSTANCE = new ShowMallProducts();
}
