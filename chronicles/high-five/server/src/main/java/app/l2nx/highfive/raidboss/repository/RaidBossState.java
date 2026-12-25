/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.boss.model;

import java.time.Instant;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param respawnAt the next spawn, {@code null} while the boss is alive
 */
@Table("raid_boss_states")
@Builder(toBuilder = true)
public record RaidBossState(@Id int npcId, Instant respawnAt, double currentHp, double currentMp) {}
