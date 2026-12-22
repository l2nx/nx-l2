/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.entity.clan.enums.CrestType;

/** @param clanHandle the clan as the client names it, 0 when it names none; it only comes back with the answer */
public record AskCrest(CrestType type, int crestId, int clanHandle) implements Command {}
