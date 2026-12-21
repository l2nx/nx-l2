/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.forum;

import app.l2nx.highfive.repository.forum.model.ForumRow;
import org.springframework.data.repository.ListCrudRepository;

public interface ForumRepository extends ListCrudRepository<ForumRow, Integer> {}
