/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** The address book, in the order the names were added. */
public record MailContactsShown(List<String> names) implements ViewEvent {}
