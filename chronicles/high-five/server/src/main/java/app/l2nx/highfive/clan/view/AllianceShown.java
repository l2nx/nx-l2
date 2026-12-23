/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

public record AllianceShown(String name, String leadingClanName, String leaderName, List<AlliedClan> clans)
        implements ViewEvent {
    public int members() {
        return clans.stream().mapToInt(AlliedClan::members).sum();
    }

    public int online() {
        return clans.stream().mapToInt(AlliedClan::online).sum();
    }

    @Builder(toBuilder = true)
    public record AlliedClan(String name, int level, String leaderName, int members, int online) {}
}
