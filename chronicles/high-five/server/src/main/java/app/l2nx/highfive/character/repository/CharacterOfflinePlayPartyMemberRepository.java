/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterOfflinePlayPartyMemberRepository
        extends ListCrudRepository<CharacterOfflinePlayPartyMember, UUID> {}
