/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.observation;

public sealed interface Observation
        permits Entered,
                RunSpeedChanged,
                WeightPenaltyShown,
                Invited,
                ClanShown,
                ObjectSeen,
                DoorSeen,
                ObjectGone,
                ObjectMoved,
                StatusChanged,
                Died,
                PartyMemberShown,
                PartyMemberLeft,
                PartyClosed,
                RaiseOffered,
                Revived,
                CastStarted {}
