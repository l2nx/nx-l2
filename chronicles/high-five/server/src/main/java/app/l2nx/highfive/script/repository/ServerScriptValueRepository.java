/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script.repository;

import org.springframework.data.repository.ListCrudRepository;

public interface ServerScriptValueRepository extends ListCrudRepository<ServerScriptValue, ServerScriptValue.Key> {}
