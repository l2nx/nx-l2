/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.repository;

import app.l2nx.highfive.skill.Certificate;
import app.l2nx.highfive.skill.CertificateProof;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** Either the book or the skill, never both. */
@Table("character_certificates")
@Builder(toBuilder = true)
public record CharacterCertificate(@Id @Embedded.Nullable Key id, UUID itemId, Integer skillId) {
    @Builder(toBuilder = true)
    public record Key(
            UUID characterId,
            int classIndex,
            @Column("certificate_level") int level) {}

    static CharacterCertificate of(UUID characterId, Certificate certificate, CertificateProof proof) {
        final Key key = new Key(characterId, certificate.classIndex(), certificate.level());
        return switch (proof) {
            case CertificateProof.Book(UUID itemId) -> new CharacterCertificate(key, itemId, null);
            case CertificateProof.Taught(int skillId) -> new CharacterCertificate(key, null, skillId);
        };
    }

    public Certificate certificate() {
        return new Certificate(id.level, id.classIndex);
    }

    public CertificateProof proof() {
        return skillId == null ? new CertificateProof.Book(itemId) : new CertificateProof.Taught(skillId);
    }
}
