/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterRebirth;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterRebirthRepository extends ListCrudRepository<CharacterRebirth, UUID> {}
