/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.command;

import app.l2nx.engine.core.session.command.Command;

/** The client noticed something the tutorial waits for: a turn of the camera, an open window. */
public record ReportTutorialEvent(int number) implements Command {}
