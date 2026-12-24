/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.matching.RoomSettings;

public record ChangeChannelRoom(int room, RoomSettings settings) implements Command {}
