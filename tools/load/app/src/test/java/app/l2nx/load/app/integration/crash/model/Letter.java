/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

/**
 * A mail with items, as a list shows it.
 *
 * @param number the server's name for it in this session
 * @param templateId of the attached item that does not stack; the bots write it into the subject
 */
@Builder(toBuilder = true)
public record Letter(int number, int templateId, boolean returnable) {}
