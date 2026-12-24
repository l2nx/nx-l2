/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.time.Instant;
import lombok.Builder;

/**
 * One line a bot has asked a warehouse to take.
 *
 * @param by the bot, who pays the fee
 * @param takenFrom somebody asked for the same from that shelf at nearly the same time: no save may show the line
 */
@Builder(toBuilder = true)
public record AskedDeposit(Instant at, String by, int templateId, Holder shelf, long pieces, boolean takenFrom) {}
