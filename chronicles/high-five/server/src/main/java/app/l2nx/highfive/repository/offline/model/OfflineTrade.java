/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.offline.model;

import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** @param title {@code null} when the trader set none */
@Table("character_offline_trades")
@Builder(toBuilder = true)
public record OfflineTrade(@Id UUID characterId, Instant startedAt, PrivateStoreType storeType, String title) {}
