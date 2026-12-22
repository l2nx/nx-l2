/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import static app.l2nx.highfive.repository.LegacyValues.nullIfZero;

import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.clan.SocialClasses;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.world.view.ClanView;

public record PlayerClan(Player player) implements ClanView {
    @Override
    public Integer clanId() {
        return nullIfZero(player.getClanId());
    }

    @Override
    public Integer crestId() {
        return nullIfZero(player.getClanCrestId());
    }

    @Override
    public Integer largeCrestId() {
        return nullIfZero(player.getClanCrestLargeId());
    }

    @Override
    public Integer allianceId() {
        return nullIfZero(player.getAllyId());
    }

    @Override
    public Integer allianceCrestId() {
        return nullIfZero(player.getAllyCrestId());
    }

    @Override
    public boolean leader() {
        return player.isClanLeader();
    }

    @Override
    public int reputation() {
        return (player.getClan() == null) ? 0 : player.getClan().getReputationScore();
    }

    @Override
    public int pledgeClass() {
        return SocialClasses.of(player);
    }

    @Override
    public int pledgeType() {
        return ClanMemberships.subunitOf(player);
    }
}
