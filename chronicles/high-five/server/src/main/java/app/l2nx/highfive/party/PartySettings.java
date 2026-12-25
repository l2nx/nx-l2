/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Parties.
 *
 * @param range how far from a kill a member has a part in it, for experience, items and quests
 * @param outlivesItsLeader whether the next member leads the party when the leader leaves it, or it ends; who loses the
 *     connection never ends it
 * @param withinEvents whether players of the same side of an event may invite each other while it lasts
 */
@Validated
@ConfigurationProperties("l2nx.party")
public record PartySettings(
        @DefaultValue("1500") @Positive int range,
        @DefaultValue("false") boolean outlivesItsLeader,
        @DefaultValue("true") boolean withinEvents) {}
