/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.observation;

import lombok.Builder;

/**
 * Another member of the load bot's party, as it joins and after every change.
 *
 * @param loadBot the index of the load bot, {@code null} for somebody else
 */
@Builder
public record PartyMemberShown(int objectId, Integer loadBot, int hp, int maxHp) implements Observation {}
