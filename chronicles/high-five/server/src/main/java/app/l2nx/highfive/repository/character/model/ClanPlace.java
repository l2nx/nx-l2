/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import java.util.UUID;
import lombok.Builder;

/** Where a character is in its clan: the subunit, and who of the clan it is linked with. */
@Builder(toBuilder = true)
public record ClanPlace(UUID characterId, UUID clanId, int pledgeType, UUID apprenticeId, UUID sponsorId) {}
