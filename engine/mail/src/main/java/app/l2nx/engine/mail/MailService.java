/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail;

import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

public interface MailService {
    /**
     * Creates the items in the mail inside the send transaction; a repeated key sends nothing again and answers
     * {@link SystemMailResult#SENT}.
     *
     * @param outcome called once on {@code resultLoop}, after an unknown commit outcome was resolved
     * @throws IllegalArgumentException at once, before anything is sent, for an item the chronicle cannot create
     */
    void sendSystem(SystemMail mail, Executor resultLoop, Consumer<SystemMailOutcome> outcome);

    void hasAttached(UUID characterId, IntSet itemTemplateIds, Executor resultLoop, Consumer<Boolean> result);

    /**
     * Settles the character's mail in one transaction: returns received mail to living senders, destroys the rest.
     * Remove the character's row only once {@code done} got {@code true}.
     */
    void onCharacterDeleted(UUID characterId, UUID idempotencyKey, Executor resultLoop, Consumer<Boolean> done);

    /** Called on the world loop. */
    void onWorldEntered(MailActor actor);
}
