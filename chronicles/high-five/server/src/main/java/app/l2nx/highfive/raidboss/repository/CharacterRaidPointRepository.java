/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterRaidPoint;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterRaidPointRepository extends ListCrudRepository<CharacterRaidPoint, CharacterRaidPoint.Key> {}
