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
package app.l2nx.highfive.character;

import app.l2nx.highfive.autoplay.AutoPlayers;
import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.custom.AutoPlayConfig;
import app.l2nx.highfive.config.custom.AutoPotionsConfig;
import app.l2nx.highfive.config.custom.DualboxCheckConfig;
import app.l2nx.highfive.config.custom.OfflinePlayConfig;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.Premiums;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlayPartyMember;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlaySetting;
import app.l2nx.highfive.repository.offline.model.OfflinePlayEntryType;
import app.l2nx.highfive.taskmanagers.AutoPotionTaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Characters that go on hunting by themselves after their players have left, also after a restart. */
public final class OfflinePlays {
    private static final ComponentKey<Left> LEFT = ComponentKey.of(Left.class);

    private OfflinePlays() {}

    private record Left() {}

    /** The state alone, for a character that comes back into the world without its player. */
    public static void begin(Player player) {
        LEFT.attach(player, new Left());
    }

    public static void end(Player player) {
        LEFT.detach(player);
    }

    public static boolean isOn(Player player) {
        return LEFT.get(player) != null;
    }

    /** The player leaves, the character stays. Refused when too many of one address have stayed already. */
    public static void leave(Player player) {
        if (Premiums.isOn(player)
                && (DualboxCheckConfig.DUALBOX_CHECK_MAX_OFFLINEPLAY_PREMIUM_PER_IP > 0)
                && !AntiFeedManager.getInstance()
                        .tryAddPlayer(
                                AntiFeedManager.OFFLINE_PLAY,
                                player,
                                DualboxCheckConfig.DUALBOX_CHECK_MAX_OFFLINEPLAY_PREMIUM_PER_IP)) {
            String limit = String.valueOf(AntiFeedManager.getInstance()
                    .getLimit(player, DualboxCheckConfig.DUALBOX_CHECK_MAX_OFFLINEPLAY_PER_IP));
            player.tell(ServerTextShown.builder(ServerText.OFFLINE_PLAYERS_PER_IP)
                    .text(limit)
                    .build());
            return;
        } else if ((DualboxCheckConfig.DUALBOX_CHECK_MAX_OFFLINEPLAY_PER_IP > 0)
                && !AntiFeedManager.getInstance()
                        .tryAddPlayer(
                                AntiFeedManager.OFFLINE_PLAY,
                                player,
                                DualboxCheckConfig.DUALBOX_CHECK_MAX_OFFLINEPLAY_PER_IP)) {
            String limit = String.valueOf(AntiFeedManager.getInstance()
                    .getLimit(player, DualboxCheckConfig.DUALBOX_CHECK_MAX_OFFLINEPLAY_PER_IP));
            player.tell(ServerTextShown.builder(ServerText.OFFLINE_PLAYERS_PER_IP)
                    .text(limit)
                    .build());
            return;
        }

        AntiFeedManager.getInstance().removeClient(AntiFeedManager.GAME_ID, player.getClient());

        player.tell(WorldLeft.INSTANCE);

        if (OfflinePlayConfig.OFFLINE_PLAY_SET_NAME_COLOR) {
            player.getAppearance().setNameColor(OfflinePlayConfig.OFFLINE_PLAY_NAME_COLOR);
        }

        if (!OfflinePlayConfig.OFFLINE_PLAY_ABNORMAL_EFFECTS.isEmpty()) {
            VisualEffects.start(
                    player,
                    true,
                    OfflinePlayConfig.OFFLINE_PLAY_ABNORMAL_EFFECTS.get(
                            ClockBridge.random().nextInt(OfflinePlayConfig.OFFLINE_PLAY_ABNORMAL_EFFECTS.size())));
        }

        player.broadcastUserInfo();

        begin(player);
        player.getClient().setDetached(true);
        player.clientView().close();
    }

    /** @return the automatic play to restore after a restart: present while the character plays offline */
    public static List<CharacterOfflinePlaySetting> settingRowsOf(Player player) {
        if (!OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS || !isOn(player) || !AutoPlayers.isPlaying(player)) {
            return List.of();
        }
        final List<CharacterOfflinePlaySetting> rows = new ArrayList<>();
        rows.add(row(player, OfflinePlayEntryType.PLAYING, null));
        AutoShots.of(player)
                .forEach((int itemId) -> rows.add(row(player, OfflinePlayEntryType.ACTIVE_SOULSHOT, itemId)));
        if (AutoPotionsConfig.AUTO_POTIONS_ENABLED
                && AutoPotionTaskManager.getInstance().hasPlayer(player)) {
            rows.add(row(player, OfflinePlayEntryType.CUSTOM_AUTO_POTION_SYSTEM, null));
        }
        return rows;
    }

    private static CharacterOfflinePlaySetting row(Player player, OfflinePlayEntryType entryType, Integer targetId) {
        return new CharacterOfflinePlaySetting(CharacterOfflinePlaySetting.Key.builder()
                .characterId(player.getCharacterId())
                .entryType(entryType)
                .targetId(targetId)
                .build());
    }

    /** @return the group to restore after a restart: present while both this member and its leader play automatically */
    public static Optional<CharacterOfflinePlayPartyMember> partyRowOf(Player player) {
        if (!OfflinePlayConfig.RESTORE_AUTO_PLAY_OFFLINERS
                || !AutoPlayConfig.ENABLE_AUTO_ASSIST
                || !AutoPlayers.isPlaying(player)) {
            return Optional.empty();
        }
        final Party party = player.getParty();
        if ((party == null) || party.isLeader(player)) {
            return Optional.empty();
        }
        final Player leader = party.getLeader();
        if (!AutoPlayers.isPlaying(leader)) {
            return Optional.empty();
        }
        return Optional.of(CharacterOfflinePlayPartyMember.builder()
                .characterId(player.getCharacterId())
                .leaderCharacterId(leader.getCharacterId())
                .distributionType(party.getDistributionType())
                .build());
    }
}
