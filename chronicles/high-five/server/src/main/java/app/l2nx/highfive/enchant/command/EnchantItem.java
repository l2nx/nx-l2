/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.command;

import app.l2nx.engine.core.session.command.Command;
import lombok.Builder;

/**
 * @param afterABar the client shows a bar that has to fill first
 * @param windowStays the client keeps its window open after the end, for the next item with the same scrolls
 */
@Builder(toBuilder = true)
public record EnchantItem(int itemHandle, boolean afterABar, boolean windowStays) implements Command {}
