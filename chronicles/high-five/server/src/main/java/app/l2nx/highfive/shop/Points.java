/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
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
            case PC_CAFE -> player.getPcCafePoints() < amount ? MessageKey.YOU_ARE_SHORT_OF_ACCUMULATED_POINTS : null;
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
            case FAME -> player.getFame() < amount ? MessageKey.YOU_DON_T_HAVE_ENOUGH_REPUTATION_TO_DO_THAT : null;
        };
    }

    /** Whether at least one more can be had. */
    public boolean hasRoom(Player player) {
        return switch (this) {
            case PC_CAFE -> player.getPcCafePoints() < PremiumSystemConfig.PC_CAFE_MAX_POINTS;
            case CLAN_REPUTATION ->
                (player.getClan() != null) && (player.getClan().getReputationScore() < Clan.MAX_REPUTATION_SCORE);
            case FAME -> player.getFame() < PlayerConfig.MAX_PERSONAL_FAME_POINTS;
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
                player.setFame(player.getFame() - (int) amount);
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
                player.setFame((int) Math.min(PlayerConfig.MAX_PERSONAL_FAME_POINTS, player.getFame() + amount));
                player.updateUserInfo();
            }
        }
    }
}
