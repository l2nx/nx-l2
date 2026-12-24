/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.managers.PcCafePoints;
import app.l2nx.highfive.managers.PcCafePointsManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** What a multisell takes or gives and is no item. */
@Getter
@RequiredArgsConstructor
public enum Points {
    PC_CAFE(-100),
    CLAN_REPUTATION(-200),
    FAME(-300);

    /** In the place of the id of an item, in the lists and for the client. */
    private final int id;

    /** @return {@code null} for the id of an item */
    public static Points of(int id) {
        if (id > 0) {
            return null;
        }
        return Arrays.stream(values())
                .filter(points -> points.id == id)
                .findFirst()
                .orElse(null);
    }

    /** @return why the player cannot pay; {@code null} when they can */
    public MessageKey obstacle(Player player, long amount) {
        return switch (this) {
            case PC_CAFE -> PcCafePoints.of(player) < amount ? MessageKey.YOU_ARE_SHORT_OF_ACCUMULATED_POINTS : null;
            case CLAN_REPUTATION -> {
                final Clan clan = player.getClan();
                if (clan == null) {
                    yield MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION;
                }
                if (!player.isClanLeader()) {
                    yield MessageKey.ONLY_THE_CLAN_LEADER_IS_ENABLED;
                }
                yield clan.getReputationScore() < amount ? MessageKey.THE_CLAN_REPUTATION_SCORE_IS_TOO_LOW : null;
            }
            case FAME -> Fame.of(player) < amount ? MessageKey.YOU_DON_T_HAVE_ENOUGH_REPUTATION_TO_DO_THAT : null;
        };
    }

    /** Whether at least one more can be had. */
    public boolean hasRoom(Player player) {
        return switch (this) {
            case PC_CAFE -> PcCafePoints.of(player) < PremiumSystemConfig.PC_CAFE_MAX_POINTS;
            case CLAN_REPUTATION ->
                (player.getClan() != null) && (player.getClan().getReputationScore() < Clan.MAX_REPUTATION_SCORE);
            case FAME -> Fame.of(player) < PlayerConfig.MAX_PERSONAL_FAME_POINTS;
        };
    }

    /** Only of a player without an {@link #obstacle}. */
    public void take(Player player, long amount) {
        switch (this) {
            case PC_CAFE -> PcCafePointsManager.change(player, -amount);
            case CLAN_REPUTATION -> {
                player.getClan().takeReputationScore((int) amount);
                player.tell(
                        MessageShown.builder(MessageKey.S1_POINTS_HAVE_BEEN_DEDUCTED_FROM_THE_CLAN_S_REPUTATION_SCORE)
                                .number(amount)
                                .build());
            }
            case FAME -> {
                Fame.set(player, Fame.of(player) - (int) amount);
                player.updateUserInfo();
            }
        }
    }

    /** What does not fit is lost. */
    public void give(Player player, long amount) {
        switch (this) {
            case PC_CAFE -> PcCafePointsManager.change(player, amount);
            case CLAN_REPUTATION ->
                player.getClan().addReputationScore((int) Math.min(Clan.MAX_REPUTATION_SCORE, amount));
            case FAME -> {
                Fame.set(player, (int) Math.min(PlayerConfig.MAX_PERSONAL_FAME_POINTS, Fame.of(player) + amount));
                player.updateUserInfo();
            }
        }
    }
}
