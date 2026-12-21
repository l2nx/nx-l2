/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.minigame.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** The adena bet on a lane of the running race; a lane nobody bet on has no row. */
@Table("monster_race_bets")
public record MonsterRaceBet(@Id int lane, long betTotal) {}
