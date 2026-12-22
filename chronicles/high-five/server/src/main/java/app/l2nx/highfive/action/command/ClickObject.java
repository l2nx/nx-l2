/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import app.l2nx.engine.core.session.command.Command;
import lombok.Builder;

/** @param shift held during the click: the object is selected without acting on it, a game master gets its data */
@Builder(toBuilder = true)
public record ClickObject(int handle, boolean shift) implements Command {}
