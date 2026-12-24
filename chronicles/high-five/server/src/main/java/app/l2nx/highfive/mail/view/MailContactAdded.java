/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The answer to a name for the address book; why it was refused is said in a message. */
public record MailContactAdded(String name, boolean added) implements ViewEvent {}
