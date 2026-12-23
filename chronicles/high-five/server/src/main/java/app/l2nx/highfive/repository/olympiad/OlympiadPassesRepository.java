/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.olympiad;

import app.l2nx.highfive.repository.olympiad.model.OlympiadPasses;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface OlympiadPassesRepository extends ListCrudRepository<OlympiadPasses, UUID> {}
