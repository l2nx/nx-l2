/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.world;

import app.l2nx.highfive.repository.world.model.AirshipLicense;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface AirshipRepository extends ListCrudRepository<AirshipLicense, UUID> {}
