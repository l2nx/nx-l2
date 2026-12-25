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
 * State of a grand boss. HP and MP are both set or both {@code null}, and so are the four position components:
 * {@code null} spawns the boss at its datapack point with its template HP and MP.
 *
 * @param status per-boss script constant, 0 to 3
 * @param respawnAt the next spawn, {@code null} when none is scheduled
 */
@Table("grand_boss_states")
@Builder(toBuilder = true)
public record GrandBossState(
        @Id int npcId,
        int status,
        Instant respawnAt,
        Double currentHp,
        Double currentMp,
        Integer x,
        Integer y,
        Integer z,
        Integer heading) {}
