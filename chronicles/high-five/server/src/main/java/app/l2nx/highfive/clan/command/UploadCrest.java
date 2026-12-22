/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.entity.clan.enums.CrestType;

/** @param picture empty to take the crest away */
public record UploadCrest(CrestType type, byte[] picture) implements Command {}
