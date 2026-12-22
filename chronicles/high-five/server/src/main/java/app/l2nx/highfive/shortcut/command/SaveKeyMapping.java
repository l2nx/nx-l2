/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import app.l2nx.engine.core.session.command.Command;
import lombok.Builder;

/** @param format as in {@link LoadKeyMapping} */
@Builder(toBuilder = true)
public record SaveKeyMapping(String format, byte[] mapping) implements Command {}
