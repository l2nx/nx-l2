/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

/** What a case has left behind is not there when the case is played again: the script remembers something of the first time. */
final class NotThereException extends IllegalStateException {
    NotThereException(QuestMove move) {
        super("not there when played again: " + move);
    }
}
