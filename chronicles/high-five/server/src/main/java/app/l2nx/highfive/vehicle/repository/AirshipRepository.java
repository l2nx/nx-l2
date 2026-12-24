/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.repository;

import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface AirshipRepository extends ListCrudRepository<AirshipLicense, UUID> {}
