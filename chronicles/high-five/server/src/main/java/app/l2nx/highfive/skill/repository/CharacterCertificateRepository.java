/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterCertificateRepository
        extends ListCrudRepository<CharacterCertificate, CharacterCertificate.Key> {
    @Query("SELECT * FROM character_certificates WHERE character_id IN (:characterIds)")
    List<CharacterCertificate> findAllByCharacterIds(Collection<UUID> characterIds);
}
