/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.account;

import app.l2nx.highfive.repository.account.model.AccountPrimePoints;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface AccountPrimePointsRepository extends ListCrudRepository<AccountPrimePoints, UUID> {}
