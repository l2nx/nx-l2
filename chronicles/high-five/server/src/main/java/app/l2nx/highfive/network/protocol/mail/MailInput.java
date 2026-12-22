/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.mail;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.protocol.codec.PacketDecodeException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;

/** The mails a client names by the numbers of its session. */
@Slf4j
public final class MailInput {
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private MailInput() {}

    /** Leaves out the numbers this session did not give. */
    public static List<UUID> mails(GameConnection connection, List<Integer> numbers) {
        final MailNumbers table = MailNumbers.of(connection);
        final List<UUID> mails = new ArrayList<>(numbers.size());
        for (int number : numbers) {
            final UUID mail = table.mail(number);
            if (mail != null) {
                mails.add(mail);
            }
        }
        final int unknown = numbers.size() - mails.size();
        if ((unknown > 0) && RATE.tryAcquire("mail-delete-unknown-number")) {
            log.debug(
                    "Dropped {} unknown mail numbers of {} from a delete by {}",
                    unknown,
                    numbers.size(),
                    connection.client());
        }
        return mails;
    }

    /** @throws PacketDecodeException for a number this session did not give */
    public static UUID mail(GameConnection connection, int number) {
        final UUID mail = MailNumbers.of(connection).mail(number);
        if (mail == null) {
            throw new PacketDecodeException("Unknown mail number " + number);
        }
        return mail;
    }
}
