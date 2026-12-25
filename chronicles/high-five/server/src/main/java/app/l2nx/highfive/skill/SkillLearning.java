/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.skill;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.skill.view.SkillsToLearnShown;
import app.l2nx.highfive.skill.view.SkillsToLearnShown.Offer;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** What the trainers teach a player, and whether they may learn it there now. */
@Component
public class SkillLearning {
    private static final ComponentKey<AskedFor> ASKED_FOR = ComponentKey.of(AskedFor.class);
    private static final int LAST_CLAN_LEVEL_WITH_NEW_SKILLS = 8;
    private static final int FIRST_CLAN_LEVEL_WITH_SKILLS = 5;

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static SkillLearning instance;

    private final SkillData skills;

    SkillLearning(SkillData skills) {
        this.skills = skills;
        instance = this;
    }

    private record AskedFor(PlayerClass playerClass) {}

    /** For callers that are no beans. */
    public static SkillLearning getInstance() {
        return instance;
    }

    /** The trainer teaches the player the skills of this class, which need not be the one in play. */
    public void openClass(Player player, PlayerClass playerClass, Npc trainer) {
        ASKED_FOR.attach(player, new AskedFor(playerClass));
        open(player, SkillTreeKind.CLASS, trainer);
    }

    /** @return the class a trainer was last asked for, the one in play while there was none */
    public static PlayerClass classOf(Player player) {
        final AskedFor asked = ASKED_FOR.get(player);
        return asked == null ? player.getPlayerClass() : asked.playerClass();
    }

    /** Another class came into play. */
    public static void forgetClass(Player player) {
        ASKED_FOR.detach(player);
    }

    /** The trainer teaches the player skills of this kind from now on. */
    public void open(Player player, SkillTreeKind kind, Npc trainer) {
        NpcServices.open(player, service(kind), trainer);
        show(player, kind);
    }

    /** Shows what there is to learn, or says when there will be more. */
    public void show(Player player, SkillTreeKind kind) {
        final List<Offer> offers = SkillTreeData.getInstance().getOffered(kind, player).stream()
                .filter(learn -> skills.getSkill(learn.getSkillId(), learn.getSkillLevel()) != null)
                .map(learn -> offer(player, kind, learn))
                .toList();
        if (offers.isEmpty()) {
            tellNothingToLearn(player, kind);
        } else {
            player.tell(new SkillsToLearnShown(kind, offers));
        }
    }

    /** @return {@code null} when no trainer offers it to the player now */
    public @Nullable SkillLearn offered(Player player, SkillTreeKind kind, int skillId, int level) {
        final SkillLearn learn = SkillTreeData.getInstance().findOffered(kind, skillId, level, player);
        return (learn == null) || (skills.getSkill(skillId, level) == null) ? null : learn;
    }

    /** What a healer may learn of the skills of the other healers, none for any other class. Read-only. */
    public Collection<SkillLearn> transferSkills(PlayerClass playerClass) {
        final Map<Integer, SkillLearn> tree = SkillTreeData.getInstance().getTransferSkillTree(playerClass);
        return tree == null ? List.of() : tree.values();
    }

    /**
     * Asked anew for each window and each skill: the player may have left the trainer, the clan or the class.
     *
     * @return {@code null} when nobody teaches the player this kind now; they are told
     */
    public @Nullable Npc trainerOf(Player player, SkillTreeKind kind) {
        final NpcService service = service(kind);
        // A game master is served far away as well, but the items are taken by somebody.
        final Npc trainer = NpcServices.admits(player, service) ? NpcServices.npcOf(player, service) : null;
        final ViewEvent refusal = trainer == null ? ActionCancelled.INSTANCE : refusal(player, kind, trainer);
        if (refusal == null) {
            return trainer;
        }

        player.tell(refusal);
        if (refusal != ActionCancelled.INSTANCE) {
            player.tell(ActionCancelled.INSTANCE);
        }
        return null;
    }

    public static boolean mayTransform(Player player) {
        if (GameSettings.SKILL_LEARNING.get().transformationsWithoutQuest()) {
            return true;
        }

        final QuestState quest = player.getQuestState("Q00136_MoreThanMeetsTheEye");
        return (quest != null) && quest.isCompleted();
    }

    private static @Nullable ViewEvent refusal(Player player, SkillTreeKind kind, Npc trainer) {
        return switch (kind) {
            case CLASS -> trainer.getTemplate().canTeach(classOf(player)) ? null : ActionCancelled.INSTANCE;
            case PLEDGE -> player.isClanLeader() ? null : MessageShown.of(MessageKey.ONLY_THE_CLAN_LEADER_IS_ENABLED);
            case SUBPLEDGE -> refusalOfSquads(player);
            case TRANSFORM -> refusalWithoutTheQuest(player);
            case SUBCLASS -> refusalOfCertificates(player);
            case FISHING, COLLECT, TRANSFER -> null;
        };
    }

    private static @Nullable ViewEvent refusalWithoutTheQuest(Player player) {
        return mayTransform(player)
                ? null
                : MessageShown.of(MessageKey.YOU_HAVE_NOT_COMPLETED_THE_NECESSARY_QUEST_FOR_SKILL_ACQUISITION);
    }

    private static @Nullable ViewEvent refusalOfCertificates(Player player) {
        return PlayerClasses.of(player).isSubclassInPlay()
                ? MessageShown.of(
                        MessageKey
                                .THIS_SKILL_CANNOT_BE_LEARNED_WHILE_IN_THE_SUB_CLASS_STATE_PLEASE_TRY_AGAIN_AFTER_CHANGING_TO_THE_MAIN_CLASS)
                : refusalWithoutTheQuest(player);
    }

    private static @Nullable ViewEvent refusalOfSquads(Player player) {
        if (!player.isClanLeader()) {
            return MessageShown.of(MessageKey.ONLY_THE_CLAN_LEADER_IS_ENABLED);
        }

        final Clan clan = player.getClan();
        return (clan.getCastleId() == 0) && (clan.getFortId() == 0)
                ? MessageShown.of(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT)
                : null;
    }

    private static NpcService service(SkillTreeKind kind) {
        return switch (kind) {
            case CLASS -> NpcService.CLASS_SKILLS;
            case FISHING -> NpcService.FISHING_SKILLS;
            case COLLECT -> NpcService.COLLECT_SKILLS;
            case TRANSFER -> NpcService.TRANSFER_SKILLS;
            case TRANSFORM -> NpcService.TRANSFORM_SKILLS;
            case SUBCLASS -> NpcService.SUBCLASS_SKILLS;
            case PLEDGE -> NpcService.CLAN_SKILLS;
            case SUBPLEDGE -> NpcService.SUBUNIT_SKILLS;
        };
    }

    private static Offer offer(Player player, SkillTreeKind kind, SkillLearn learn) {
        return Offer.builder()
                .skillId(learn.getSkillId())
                .level(learn.getSkillLevel())
                .points(LearnPrice.of(player, kind, learn).points())
                .characterLevel(learn.getGetLevel())
                .condition(
                        switch (kind) {
                            case PLEDGE -> learn.getSocialClass().ordinal();
                            case FISHING, COLLECT -> 1;
                            case CLASS, SUBPLEDGE, TRANSFORM, TRANSFER, SUBCLASS -> 0;
                        })
                .build();
    }

    private static void tellNothingToLearn(Player player, SkillTreeKind kind) {
        if (kind == SkillTreeKind.PLEDGE) {
            tellNothingForTheClan(player);
            return;
        }

        final int later = levelOfTheNextSkill(player, kind);
        if (later > 0) {
            tellToComeBack(player, later);
        } else if ((kind == SkillTreeKind.CLASS) && (player.getPlayerClass().level() == 1)) {
            player.tell(MessageShown.builder(
                            MessageKey.THERE_ARE_NO_OTHER_SKILLS_TO_LEARN_PLEASE_COME_BACK_AFTER_S1ND_CLASS_CHANGE)
                    .number(2)
                    .build());
        } else {
            player.tell(MessageKey.THERE_ARE_NO_OTHER_SKILLS_TO_LEARN);
        }
    }

    private static int levelOfTheNextSkill(Player player, SkillTreeKind kind) {
        final SkillTreeData trees = SkillTreeData.getInstance();
        final Map<Integer, SkillLearn> tree = switch (kind) {
            case CLASS -> trees.getCompleteClassSkillTree(classOf(player));
            case FISHING -> trees.getFishingSkillTree();
            case COLLECT -> trees.getCollectSkillTree();
            case TRANSFORM -> trees.getTransformSkillTree();
            case PLEDGE, SUBPLEDGE, TRANSFER, SUBCLASS -> Map.of();
        };
        return tree.isEmpty() ? 0 : trees.getMinLevelForNewSkill(player, tree);
    }

    private static void tellNothingForTheClan(Player leader) {
        final int level = leader.getClan().getLevel();
        if (level < LAST_CLAN_LEVEL_WITH_NEW_SKILLS) {
            tellToComeBack(leader, Math.max(FIRST_CLAN_LEVEL_WITH_SKILLS, level + 1));
            return;
        }

        final HtmlDialog page = new HtmlDialog();
        page.setFile(leader, "data/html/villagemaster/NoMoreSkills.htm");
        leader.showHtml(page);
    }

    private static void tellToComeBack(Player player, int level) {
        player.tell(MessageShown.builder(
                        MessageKey.YOU_DO_NOT_HAVE_ANY_FURTHER_SKILLS_TO_LEARN_COME_BACK_WHEN_YOU_HAVE_REACHED_LEVEL_S1)
                .number(level)
                .build());
    }
}
