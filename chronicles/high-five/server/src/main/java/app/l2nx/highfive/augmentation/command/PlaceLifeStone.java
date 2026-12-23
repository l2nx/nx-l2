/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation.command;

import app.l2nx.engine.core.session.command.Command;

public record PlaceLifeStone(int itemHandle, int stoneHandle) implements Command {}
