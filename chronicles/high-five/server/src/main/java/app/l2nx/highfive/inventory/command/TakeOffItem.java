/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.entity.item.enums.BodyPart;

/** @param bodyPart where the item is worn */
public record TakeOffItem(BodyPart bodyPart) implements Command {}
