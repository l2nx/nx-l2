/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan;

import app.l2nx.highfive.repository.clan.model.ClanNotice;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface ClanNoticeRepository extends ListCrudRepository<ClanNotice, UUID> {}
