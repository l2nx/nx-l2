/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import java.util.UUID;

/** What a player holds for a certificate: the book it was, or the skill the book was given for. */
public sealed interface CertificateProof {
    /** @param itemId of the very book, whether the player still has it or not */
    record Book(UUID itemId) implements CertificateProof {}

    record Taught(int skillId) implements CertificateProof {}
}
