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
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSkillLearn;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.skill.Certificate;
import app.l2nx.highfive.skill.CertificateProof;
import app.l2nx.highfive.skill.Certificates;
import app.l2nx.highfive.skill.ClanTeaching;
import app.l2nx.highfive.skill.LearnPrice;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.SkillTaught;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.skill.view.SkillLearned;
import app.l2nx.highfive.util.PacketLimit;
import java.util.Map;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Everything is asked anew: the window the player answers may be old. The price and the skill are saved together. */
@Slf4j
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class LearnSkillHandler implements ContextCommandHandler<Player, LearnSkill> {
    private final SkillLearning learning;
    private final SkillData skills;
    private final ClanTeaching teaching;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, LearnSkill command) {
        WorldPartition.writeBehind().move(() -> learn(player, command));
    }

    private void learn(Player player, LearnSkill command) {
        final SkillTreeKind kind = command.kind();
        if (Shapes.isTransformed(player) || player.isMounted()) {
            refuse(
                    player,
                    MessageKey
                            .YOU_CANNOT_USE_THE_SKILL_ENHANCING_FUNCTION_IN_THIS_CLASS_YOU_CAN_USE_THE_SKILL_ENHANCING_FUNCTION_UNDER_OFF_BATTLE_STATUS_AND_CANNOT_USE_THE_FUNCTION_WHILE_TRANSFORMING_BATTLING_AND_ON_BOARD);
            return;
        }

        if (!player.getClient().getFloodProtectors().admits(PacketLimit.PLAYER_ACTION)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final Npc trainer = learning.trainerOf(player, kind);
        if (trainer == null) {
            return;
        }

        final SkillLearn learn = learning.offered(player, kind, command.skillId(), command.level());
        if (learn == null) {
            log.warn("{} asked for a skill no trainer offers them now: {}", player, command);
            refuse(player, MessageKey.YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
            return;
        }

        final Skill skill = skills.getSkill(command.skillId(), command.level());
        final LearnPrice price = LearnPrice.of(player, kind, learn);
        switch (kind) {
            case PLEDGE -> teachClan(player, trainer, skill, null, price);
            case SUBPLEDGE -> teachSquad(player, trainer, skill, command.subunit(), price);
            case SUBCLASS -> teachByCertificate(player, trainer, learn, skill, price);
            case CLASS, FISHING, COLLECT, TRANSFORM, TRANSFER -> {
                if (pay(player, trainer, kind, learn, price)) {
                    teach(player, trainer, kind, skill);
                }
            }
        }
    }

    private void teachSquad(Player leader, Npc trainer, Skill skill, int subunit, LearnPrice price) {
        if (teaching.isNext(leader.getClan(), subunit, skill)) {
            teachClan(leader, trainer, skill, subunit, price);
        } else {
            refuse(leader, MessageKey.THIS_SQUAD_SKILL_HAS_ALREADY_BEEN_ACQUIRED);
        }
    }

    /** @param subunit {@code null} for a skill of the whole clan */
    private void teachClan(Player leader, Npc trainer, Skill skill, @Nullable Integer subunit, LearnPrice price) {
        final SkillTreeKind kind = subunit == null ? SkillTreeKind.PLEDGE : SkillTreeKind.SUBPLEDGE;
        final Clan clan = leader.getClan();
        if (clan.getReputationScore() < price.points()) {
            refuseAndShow(
                    leader,
                    kind,
                    MessageKey
                            .THE_ATTEMPT_TO_ACQUIRE_THE_SKILL_HAS_FAILED_BECAUSE_OF_AN_INSUFFICIENT_CLAN_REPUTATION_SCORE);
            return;
        }

        if (!Items.chargeAll(ItemProcessType.FEE, leader, price.items(), trainer)) {
            refuseAndShow(
                    leader,
                    kind,
                    MessageKey.YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
            return;
        }

        if (price.points() > 0) {
            clan.takeReputationScore(price.points());
        }
        teaching.teach(clan, subunit, skill);

        if (price.points() > 0) {
            leader.tell(MessageShown.builder(MessageKey.S1_POINTS_HAVE_BEEN_DEDUCTED_FROM_THE_CLAN_S_REPUTATION_SCORE)
                    .number(price.points())
                    .build());
        }
        leader.tell(SkillLearned.INSTANCE);
        learning.show(leader, kind);
    }

    /** Each certificate of a subclass is one book, and after the lesson it is the skill in place of the book. */
    private void teachByCertificate(Player player, Npc trainer, SkillLearn learn, Skill skill, LearnPrice price) {
        final Certificate certificate = certificateFor(player, price);
        if (certificate == null) {
            refuse(player, MessageKey.YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
        } else if (pay(player, trainer, SkillTreeKind.SUBCLASS, learn, price)) {
            Certificates.giveFor(player, certificate, skill.getId());
            teach(player, trainer, SkillTreeKind.SUBCLASS, skill);
        }
    }

    /** @return the one whose book pays; {@code null} when the player holds none for this skill */
    private static @Nullable Certificate certificateFor(Player player, LearnPrice price) {
        for (Map.Entry<Certificate, CertificateProof> taken :
                Certificates.of(player).entrySet()) {
            if (taken.getValue() instanceof CertificateProof.Book book) {
                final Item held = Certificates.find(player.getInventory(), book);
                if (held == null) {
                    log.warn("{} no longer holds the {} of {}", player, book, taken.getKey());
                } else if (price.items().stream().mapToInt(ItemHolder::getId).anyMatch(id -> id == held.getId())) {
                    return taken.getKey();
                }
            }
        }
        return null;
    }

    private boolean pay(Player player, Npc trainer, SkillTreeKind kind, SkillLearn learn, LearnPrice price) {
        if (learn.getGetLevel() > player.getLevel()) {
            refuse(player, MessageKey.YOU_DO_NOT_MEET_THE_SKILL_LEVEL_REQUIREMENTS);
            return false;
        }

        if (price.points() > player.getSp()) {
            refuseAndShow(player, kind, MessageKey.YOU_DO_NOT_HAVE_ENOUGH_SP_TO_LEARN_THIS_SKILL);
            return false;
        }

        for (SkillHolder needed : learn.getPreReqSkills()) {
            if (Skills.levelFrom(player, SkillSource.LEARNED, needed.getSkillId()) < needed.getSkillLevel()) {
                refuse(
                        player,
                        needed.getSkillId() == CommonSkill.ONYX_BEAST_TRANSFORMATION.getId()
                                ? MessageKey.YOU_MUST_LEARN_THE_ONYX_BEAST_SKILL_BEFORE_YOU_CAN_ACQUIRE_FURTHER_SKILLS
                                : MessageKey
                                        .YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
                return false;
            }
        }

        if (!Items.chargeAll(ItemProcessType.FEE, player, price.items(), trainer)) {
            refuseAndShow(
                    player,
                    kind,
                    MessageKey.YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
            return false;
        }

        if (price.points() > 0) {
            player.setSp(player.getSp() - price.points());
            player.updateUserInfo();
        }
        return true;
    }

    private void teach(Player player, Npc trainer, SkillTreeKind kind, Skill skill) {
        // First of all: nothing told here may cost the player what is paid.
        LearnedSkills.learn(player, skill);
        player.tell(MessageShown.builder(MessageKey.YOU_HAVE_EARNED_S1_2)
                .skill(skill.getId(), skill.getLevel())
                .build());
        player.tell(SkillLearned.INSTANCE);
        SkillList.showSoon(player);
        Shortcuts.changeSkillLevel(player, skill.getId(), skill.getLevel());
        learning.show(player, kind);

        DomainEvents.publish(new SkillTaught(player, skill));

        if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_SKILL_LEARN, trainer)) {
            EventDispatcher.getInstance()
                    .notifyEventAsync(
                            OnPlayerSkillLearn.builder()
                                    .trainer(trainer)
                                    .player(player)
                                    .skill(skill)
                                    .acquireType(kind)
                                    .build(),
                            trainer);
        }
    }

    private void refuseAndShow(Player player, SkillTreeKind kind, MessageKey reason) {
        refuse(player, reason);
        learning.show(player, kind);
    }

    private static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }
}
