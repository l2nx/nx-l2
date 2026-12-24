/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.login;

import app.l2nx.highfive.session.SessionKey;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Messages sent while the link is down are dropped, commands excepted; a call that awaits an answer returns
 * {@code false} when its request did not go out. No call waits for the link: the world loop makes them too.
 */
public interface LoginPort {
    /** The answer arrives as an {@code AuthenticationResult}. */
    boolean authenticate(UUID requestId, String login, SessionKey key);

    void accountsEntered(List<UUID> accountIds);

    void accountLeft(UUID accountId);

    /** @param route the client's address, then the four hops it traced */
    void reportRoute(UUID accountId, List<String> route);

    /** Kept until {@link #commandApplied}: sent now while the link is up and again after every Register. */
    void sendCommand(LoginCommand command);

    void commandApplied(UUID commandId);

    /** The answer arrives as a {@code PasswordChangeResult}. */
    boolean changePassword(
            UUID requestId, UUID accountId, String characterName, String oldPassword, String newPassword);

    /** @param deleteTimes one per character marked for deletion, so its size is not {@code count} */
    void reportCharacters(UUID accountId, int count, List<Instant> deleteTimes);

    void publishListing(Map<ListingAttribute, Integer> attributes);
}
