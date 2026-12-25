/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * What players and their servitors may do for a raid boss, and against it.
 *
 * @param healsRefused their heals do not work on it
 * @param buffsRefused their buffs do not work on it
 * @param withoutCurse who is more than 8 levels above it can attack it, and help or hinder others at it, without being turned
 *     to stone or silenced
 */
@ConfigurationProperties("l2nx.raid-boss.support")
public record RaidBossSupportSettings(
        @DefaultValue("false") boolean healsRefused,
        @DefaultValue("false") boolean buffsRefused,
        @DefaultValue("false") boolean withoutCurse) {}
