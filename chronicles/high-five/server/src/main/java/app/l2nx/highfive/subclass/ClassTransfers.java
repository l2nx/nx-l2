/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.clan.ClanDepartures;
import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.clan.view.ClanMemberLeft;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.data.xml.CategoryData;
import app.l2nx.highfive.data.xml.PlayerTemplateData;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionChange;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.PartyWindows;
import app.l2nx.highfive.playerclass.PlayedClasses;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.util.concurrent.TimeUnit;

/** The class in play becomes the next one of its line: a class transfer. */
public final class ClassTransfers {
    private ClassTransfers() {}

    public static void transfer(Player player, int classId) {
        if (apply(player, classId)) {
            announce(player);
        }
    }

    /** Without the news about it, for a character that is still being loaded. */
    static boolean apply(Player player, int classId) {
        final PlayedClasses classes = PlayerClasses.of(player);
        if (classes.isChanging()) {
            return false;
        }
        if (!isKnown(classId)) {
            throw new IllegalArgumentException("No template of class " + classId);
        }

        PlayerClasses.setChanging(player, true);

        try {
            if ((player.getLvlJoinedAcademy() != 0)
                    && (player.getClan() != null)
                    && CategoryData.getInstance().isInCategory(CategoryType.THIRD_CLASS_GROUP, classId)) {
                if (player.getLvlJoinedAcademy() <= 16) {
                    player.getClan().addReputationScore(FeatureConfig.JOIN_ACADEMY_MAX_REP_SCORE);
                } else if (player.getLvlJoinedAcademy() >= 39) {
                    player.getClan().addReputationScore(FeatureConfig.JOIN_ACADEMY_MIN_REP_SCORE);
                } else {
                    player.getClan()
                            .addReputationScore(FeatureConfig.JOIN_ACADEMY_MAX_REP_SCORE
                                    - ((player.getLvlJoinedAcademy() - 16) * 20));
                }

                player.setLvlJoinedAcademy(0);

                final MessageShownBuilder msg = MessageShown.builder(MessageKey.CLAN_MEMBER_S1_HAS_BEEN_EXPELLED);
                msg.player(player.getAppearance().getVisibleName());
                player.getClan().broadcastToOnlineMembers(msg.build());
                player.getClan().broadcastToOnlineMembers(new ClanMemberLeft(player.getName()));
                ClanDepartures.takeOut(player.getClan(), player, 0);
                player.tell(
                        MessageKey
                                .CONGRATULATIONS_YOU_WILL_NOW_GRADUATE_FROM_THE_CLAN_ACADEMY_AND_LEAVE_YOUR_CURRENT_CLAN_AS_A_GRADUATE_OF_THE_ACADEMY_YOU_CAN_IMMEDIATELY_JOIN_A_CLAN_AS_A_REGULAR_MEMBER_WITHOUT_BEING_SUBJECT_TO_ANY_PENALTIES);

                ItemTransfers.give(ItemProcessType.REWARD, player, 8181, 1, null);
            }

            if (PlayerClasses.of(player).isSubclassInPlay()) {
                classes.get(classes.getIndex()).setPlayerClass(classId);
            } else {
                PlayerClasses.setBase(player, classId);
            }

            player.setTarget(player);
            Replication.emit(player, SkillAnimationPlayed.of(player, 5103, 1));
            become(player, classId);
            if (player.getPlayerClass().level() == 3) {
                player.tell(MessageKey.CONGRATULATIONS_YOU_VE_COMPLETED_YOUR_THIRD_CLASS_TRANSFER_QUEST);
            } else {
                player.tell(MessageKey.CONGRATULATIONS_YOU_VE_COMPLETED_A_CLASS_TRANSFER);
            }

            PartyWindows.tellOthersOfAChange(player);

            ClanWindows.tellMemberChanged(player);

            player.rewardSkills();

            if (!player.isGM() && PlayerConfig.DECREASE_SKILL_LEVEL) {
                player.checkPlayerSkills();
            }

            PlayerLifecycles.current().classChanged(player);
            return true;
        } finally {
            PlayerClasses.setChanging(player, false);

            WorldPartition.loop()
                    .schedule(
                            () -> {
                                player.getInventory().applyItemSkills();
                                player.sendSkillList();
                            },
                            100,
                            TimeUnit.MILLISECONDS);
        }
    }

    static boolean isKnown(int classId) {
        return PlayerTemplateData.getInstance().getTemplate(classId) != null;
    }

    /** The character is of the class from now on, with its stats; the skills are up to the caller. */
    static void become(Player player, int classId) {
        PlayerClasses.setActive(player, classId);
        player.changeTemplate(PlayerTemplateData.getInstance().getTemplate(classId));
    }

    /** After everything of the new class is in, still in the same step of the world. */
    static void announce(Player player) {
        player.tell(Subclasses.shown(player));
        EventDispatcher.getInstance()
                .notifyEvent(
                        OnPlayerProfessionChange.builder()
                                .player(player)
                                .template(player.getTemplate())
                                .subClass(PlayerClasses.of(player).isSubclassInPlay())
                                .build(),
                        player);
    }
}
