/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A change the login server applies to an account only over a value an earlier command set, so a repeat or a late
 * command changes nothing.
 *
 * @param seq the send order, {@code null} until stored
 * @param commandId {@code null} until stored
 * @param level set for {@link Kind#ACCESS_LEVEL} only
 * @param bannedUntil {@code null} lifts the ban
 * @param ip banned with the account until {@code bannedUntil}, {@code null} for the account only
 * @param issuedAt strictly increasing per game server, in whole microseconds
 */
@Table("login_commands")
@Builder(toBuilder = true)
public record LoginCommand(
        @Id Long seq,
        UUID commandId,
        UUID accountId,
        Kind kind,
        Integer level,
        Instant bannedUntil,
        String ip,
        Instant issuedAt) {
    public enum Kind {
        ACCESS_LEVEL,
        BANNED_UNTIL
    }
}
