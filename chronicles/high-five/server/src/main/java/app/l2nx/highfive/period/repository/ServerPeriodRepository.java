/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.period.repository;

import app.l2nx.highfive.period.PeriodKind;
import org.springframework.data.repository.ListCrudRepository;

public interface ServerPeriodRepository extends ListCrudRepository<ServerPeriod, PeriodKind> {}
