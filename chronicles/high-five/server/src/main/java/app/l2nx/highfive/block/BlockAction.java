/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.block;

public enum BlockAction {
    BLOCK,
    UNBLOCK,
    /** As lines of the chat. */
    LIST,
    /** As a window. */
    SHOW,
    /** The messages and the requests of everybody. */
    REFUSE_ALL,
    ACCEPT_ALL
}
