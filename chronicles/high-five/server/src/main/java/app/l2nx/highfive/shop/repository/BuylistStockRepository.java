/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item;

import app.l2nx.highfive.repository.item.model.BuylistStock;
import org.springframework.data.repository.ListCrudRepository;

public interface BuylistStockRepository extends ListCrudRepository<BuylistStock, BuylistStock.Key> {}
