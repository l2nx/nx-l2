/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail;

import app.l2nx.engine.mail.view.MailRefused;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;

/** The answer to a request for one mail that the read did not bring. Who left the world meanwhile gets none. */
@Slf4j
@Builder(toBuilder = true)
public record UnreadMail(MailParticipants participants, MailActor actor, MailAction action, UUID mailId) {
    /** The same for a mail that is settled, belongs to somebody else or never was: the answer tells nothing of others. */
    public void missing() {
        refuse(MailRefusal.ALREADY_RECEIVED);
    }

    public Consumer<RuntimeException> failed() {
        return failure -> {
            log.error("Mail {} that {} asked for cannot be read", mailId, actor.name(), failure);
            refuse(MailRefusal.FAILED);
        };
    }

    private void refuse(MailRefusal reason) {
        participants
                .online(actor.characterId())
                .filter(actor::equals)
                .ifPresent(present -> present.port().emit(MailRefused.of(action, reason)));
    }
}
