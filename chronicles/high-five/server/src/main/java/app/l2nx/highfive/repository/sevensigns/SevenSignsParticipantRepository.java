/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.sevensigns;

import app.l2nx.highfive.repository.sevensigns.model.SevenSignsParticipant;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface SevenSignsParticipantRepository extends ListCrudRepository<SevenSignsParticipant, UUID> {}
