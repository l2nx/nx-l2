/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.pet.SummonOrder;
import lombok.Builder;

/**
 * @param force attacks also whom a click would not attack
 * @param standStill uses a skill only from where it stands
 */
@Builder(toBuilder = true)
public record OrderSummon(SummonOrder order, boolean force, boolean standStill) implements Command {}
