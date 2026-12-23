/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.warehouse.ItemAmount;
import org.jspecify.annotations.Nullable;

/** @param gemstones {@code null} from a client that leaves them to the server */
public record RollAugmentation(
        int itemHandle, int stoneHandle, @Nullable ItemAmount gemstones) implements Command {}
