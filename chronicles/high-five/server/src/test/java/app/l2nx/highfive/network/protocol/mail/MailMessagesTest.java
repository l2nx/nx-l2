/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.mail;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.mail.MailAction;
import app.l2nx.engine.mail.MailRefusal;
import org.junit.jupiter.api.Test;

class MailMessagesTest {
    @Test
    void key_shouldGiveEveryRefusalOfEveryActionAMessage() {
        for (MailAction action : MailAction.values()) {
            for (MailRefusal refusal : MailRefusal.values()) {
                assertThat(MailMessages.key(action, refusal))
                        .as("%s %s", action, refusal)
                        .isNotNull();
            }
        }
    }
}
