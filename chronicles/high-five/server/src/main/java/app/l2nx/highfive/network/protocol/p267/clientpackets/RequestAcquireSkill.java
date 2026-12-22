/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.IllegalActionPunishmentType;
import app.l2nx.highfive.entity.actor.instance.Fisherman;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSkillLearn;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.AcquireSkillType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AcquireSkillDone;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AcquireSkillList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExStorageMaxCount;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeSkillList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;

/**
 * Request Acquire Skill client packet implementation.
 * @author Zoey76
 */
@Slf4j
public class RequestAcquireSkill extends ClientPacket {
    private static final String[] QUEST_VAR_NAMES = {
        "EmergentAbility65-", "EmergentAbility70-", "ClassAbility75-", "ClassAbility80-"
    };

    private int id;
    private int level;
    private AcquireSkillType skillType;
    private int subType;

    @Override
    protected void readImpl() {
        id = readInt();
        level = readInt();
        skillType = AcquireSkillType.getAcquireSkillType(readInt());
        if (skillType == AcquireSkillType.SUBPLEDGE) {
            subType = readInt();
        }
    }

    @Override
    protected void runImpl() {
        WorldPartition.writeBehind().move(this::learn);
    }

    /** The service of a trainer that teaches skills of this kind: a fisherman teaches no clan skills. */
    static NpcService service(AcquireSkillType type) {
        return switch (type) {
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

    private void learn() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (player.isTransformed() || player.isMounted()) {
            player.sendPacket(
                    SystemMessageId
                            .YOU_CANNOT_USE_THE_SKILL_ENHANCING_FUNCTION_IN_THIS_CLASS_YOU_CAN_USE_THE_SKILL_ENHANCING_FUNCTION_UNDER_OFF_BATTLE_STATUS_AND_CANNOT_USE_THE_FUNCTION_WHILE_TRANSFORMING_BATTLING_AND_ON_BOARD);
            return;
        }

        if ((level < 1) || (level > 1000) || (id < 1)) {
            PunishmentManager.handleIllegalPlayerAction(
                    player, "Wrong Packet Data in Aquired Skill", GeneralConfig.DEFAULT_PUNISH);
            log.warn("Recived Wrong Packet Data in Aquired Skill - id: {} level: {} for {}", id, level, player);
            return;
        }

        final Npc trainer = NpcServices.npcOf(player, service(skillType));
        // A game master may be far from the trainer, but the fee and the next list need one.
        if (!getClient().getFloodProtectors().canPerformPlayerAction()
                || !NpcServices.admits(player, service(skillType))
                || (trainer == null)) {
            return;
        }

        final Skill skill = SkillData.getInstance().getSkill(id, level);
        if (skill == null) {
            log.warn(
                    "{}: {} is trying to learn a null skill Id: {} level: {}!",
                    RequestAcquireSkill.class.getSimpleName(),
                    player,
                    id,
                    level);
            return;
        }

        // Hack check. Doesn't apply to all Skill Types
        final int prevSkillLevel = player.getSkillLevel(id);
        if ((prevSkillLevel > 0)
                && !((skillType == AcquireSkillType.TRANSFER) || (skillType == AcquireSkillType.SUBPLEDGE))) {
            if (prevSkillLevel == level) {
                return;
            } else if (prevSkillLevel != (level - 1)) {
                // The previous level skill has not been learned.
                player.sendPacket(SystemMessageId.THE_PREVIOUS_LEVEL_SKILL_HAS_NOT_BEEN_LEARNED);
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        player + " is requesting skill Id: " + id + " level " + level
                                + " without knowing it's previous level!",
                        IllegalActionPunishmentType.NONE);
                return;
            }
        }

        final SkillLearn s = SkillTreeData.getInstance().getSkillLearn(skillType, id, level, player);
        if (s == null) {
            return;
        }

        switch (skillType) {
            case CLASS: {
                if (checkPlayerSkill(player, trainer, s)) {
                    giveSkill(player, trainer, skill);
                }
                break;
            }
            case TRANSFORM: {
                // Hack check.
                if (!canTransform(player)) {
                    player.sendPacket(SystemMessageId.YOU_HAVE_NOT_COMPLETED_THE_NECESSARY_QUEST_FOR_SKILL_ACQUISITION);
                    PunishmentManager.handleIllegalPlayerAction(
                            player,
                            player + " is requesting skill Id: " + id + " level " + level + " without required quests!",
                            IllegalActionPunishmentType.NONE);
                    return;
                }

                if (checkPlayerSkill(player, trainer, s)) {
                    giveSkill(player, trainer, skill);
                }
                break;
            }
            case FISHING: {
                if (checkPlayerSkill(player, trainer, s)) {
                    giveSkill(player, trainer, skill);
                }
                break;
            }
            case PLEDGE: {
                if (!player.isClanLeader()) {
                    return;
                }

                final Clan clan = player.getClan();
                final int repCost = s.getLevelUpSp();
                if (clan.getReputationScore() >= repCost) {
                    if (PlayerConfig.LIFE_CRYSTAL_NEEDED) {
                        for (ItemHolder item : s.getRequiredItems()) {
                            if (!player.destroyItemByItemId(null, item.getId(), item.getCount(), trainer, false)) {
                                // Doesn't have required item.
                                player.sendPacket(
                                        SystemMessageId
                                                .YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
                                VillageMaster.showPledgeSkillList(player);
                                return;
                            }

                            final SystemMessage sm = new SystemMessage(SystemMessageId.S2_S1_HAS_DISAPPEARED);
                            sm.addItemName(item.getId());
                            sm.addLong(item.getCount());
                            player.sendPacket(sm);
                        }
                    }

                    clan.takeReputationScore(repCost);

                    final SystemMessage cr = new SystemMessage(
                            SystemMessageId.S1_POINTS_HAVE_BEEN_DEDUCTED_FROM_THE_CLAN_S_REPUTATION_SCORE);
                    cr.addInt(repCost);
                    player.sendPacket(cr);

                    clan.addNewSkill(skill);

                    clan.broadcastToOnlineMembers(new PledgeSkillList(clan));
                    player.sendPacket(new AcquireSkillDone());
                    VillageMaster.showPledgeSkillList(player);
                } else {
                    player.sendPacket(
                            SystemMessageId
                                    .THE_ATTEMPT_TO_ACQUIRE_THE_SKILL_HAS_FAILED_BECAUSE_OF_AN_INSUFFICIENT_CLAN_REPUTATION_SCORE);
                    VillageMaster.showPledgeSkillList(player);
                }
                break;
            }
            case SUBPLEDGE: {
                if (!player.isClanLeader() || !player.hasAccess(ClanAccess.MEMBER_FAME)) {
                    return;
                }

                final Clan clan = player.getClan();
                if ((clan.getFortId() == 0) && (clan.getCastleId() == 0)) {
                    return;
                }

                // Hack check. Check if SubPledge can accept the new skill:
                if (!clan.isLearnableSubPledgeSkill(skill, subType)) {
                    player.sendPacket(SystemMessageId.THIS_SQUAD_SKILL_HAS_ALREADY_BEEN_ACQUIRED);
                    PunishmentManager.handleIllegalPlayerAction(
                            player,
                            player + " is requesting skill Id: " + id + " level " + level
                                    + " without knowing it's previous level!",
                            IllegalActionPunishmentType.NONE);
                    return;
                }

                final int repCost = s.getLevelUpSp();
                if (clan.getReputationScore() < repCost) {
                    player.sendPacket(
                            SystemMessageId
                                    .THE_ATTEMPT_TO_ACQUIRE_THE_SKILL_HAS_FAILED_BECAUSE_OF_AN_INSUFFICIENT_CLAN_REPUTATION_SCORE);
                    return;
                }

                for (ItemHolder item : s.getRequiredItems()) {
                    if (!player.destroyItemByItemId(
                            ItemProcessType.FEE, item.getId(), item.getCount(), trainer, false)) {
                        player.sendPacket(
                                SystemMessageId
                                        .YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
                        return;
                    }

                    final SystemMessage sm = new SystemMessage(SystemMessageId.S2_S1_HAS_DISAPPEARED);
                    sm.addItemName(item.getId());
                    sm.addLong(item.getCount());
                    player.sendPacket(sm);
                }

                if (repCost > 0) {
                    clan.takeReputationScore(repCost);
                    final SystemMessage cr = new SystemMessage(
                            SystemMessageId.S1_POINTS_HAVE_BEEN_DEDUCTED_FROM_THE_CLAN_S_REPUTATION_SCORE);
                    cr.addInt(repCost);
                    player.sendPacket(cr);
                }

                clan.addNewSkill(skill, subType);
                clan.broadcastToOnlineMembers(new PledgeSkillList(clan));
                player.sendPacket(new AcquireSkillDone());
                showSubUnitSkillList(player);
                break;
            }
            case TRANSFER: {
                if (checkPlayerSkill(player, trainer, s)) {
                    giveSkill(player, trainer, skill);
                }
                break;
            }
            case SUBCLASS: {
                // Hack check.
                if (player.isSubClassActive()) {
                    player.sendPacket(
                            SystemMessageId
                                    .THIS_SKILL_CANNOT_BE_LEARNED_WHILE_IN_THE_SUB_CLASS_STATE_PLEASE_TRY_AGAIN_AFTER_CHANGING_TO_THE_MAIN_CLASS);
                    PunishmentManager.handleIllegalPlayerAction(
                            player,
                            player + " is requesting skill Id: " + id + " level " + level
                                    + " while Sub-Class is active!",
                            IllegalActionPunishmentType.NONE);
                    return;
                }

                // Certification Skills - Exploit fix
                if ((prevSkillLevel == -1) && (level > 1)) {
                    // The previous level skill has not been learned.
                    player.sendPacket(SystemMessageId.THE_PREVIOUS_LEVEL_SKILL_HAS_NOT_BEEN_LEARNED);
                    PunishmentManager.handleIllegalPlayerAction(
                            player,
                            player + " is requesting skill Id: " + id + " level " + level
                                    + " without knowing it's previous level!",
                            IllegalActionPunishmentType.NONE);
                    return;
                }

                QuestState qs = player.getQuestState("SubClassSkills");
                if (qs == null) {
                    final Quest subClassSkilllsQuest =
                            ScriptManager.getInstance().getScript("SubClassSkills");
                    if (subClassSkilllsQuest != null) {
                        qs = subClassSkilllsQuest.newQuestState(player);
                    } else {
                        log.warn(
                                "Null SubClassSkills quest, for Sub-Class skill Id: {} level: {} for {}!",
                                id,
                                level,
                                player);
                        return;
                    }
                }

                for (String varName : QUEST_VAR_NAMES) {
                    for (int i = 1; i <= PlayerConfig.MAX_SUBCLASS; i++) {
                        final String bookId = player.getVariables().getString(varName + i, "0");
                        if (!bookId.endsWith(";") && !bookId.equals("0")) {
                            final int bookHandle = IdManager.getInstance()
                                    .findHandle(UUID.fromString(bookId))
                                    .orElse(0);
                            final Item item = player.getInventory().getItemByObjectId(bookHandle);
                            if (item != null) {
                                for (ItemHolder itemIdCount : s.getRequiredItems()) {
                                    if (item.getId() == itemIdCount.getId()) {
                                        if (checkPlayerSkill(player, trainer, s)) {
                                            giveSkill(player, trainer, skill);

                                            // Logging the given skill.
                                            player.getVariables().set(varName + i, skill.getId() + ";");
                                        }
                                        return;
                                    }
                                }
                            } else {
                                log.warn(
                                        "Inexistent item {}, for Sub-Class skill Id: {} level: {} for {}!",
                                        bookId,
                                        id,
                                        level,
                                        player);
                            }
                        }
                    }
                }

                // Player doesn't have required item.
                player.sendPacket(
                        SystemMessageId.YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
                showSkillList(trainer, player);
                break;
            }
            case COLLECT: {
                if (checkPlayerSkill(player, trainer, s)) {
                    giveSkill(player, trainer, skill);
                }
                break;
            }
            default: {
                log.warn("Recived Wrong Packet Data in Aquired Skill, unknown skill type:{}", skillType);
                break;
            }
        }
    }

    public static void showSubUnitSkillList(Player player) {
        final List<SkillLearn> skills = SkillTreeData.getInstance().getAvailableSubPledgeSkills(player.getClan());
        final AcquireSkillList asl = new AcquireSkillList(AcquireSkillType.SUBPLEDGE);
        int count = 0;
        for (SkillLearn s : skills) {
            if (SkillData.getInstance().getSkill(s.getSkillId(), s.getSkillLevel()) != null) {
                asl.addSkill(s.getSkillId(), s.getSkillLevel(), s.getSkillLevel(), s.getLevelUpSp(), 0);
                ++count;
            }
        }

        if (count == 0) {
            player.sendPacket(SystemMessageId.THERE_ARE_NO_OTHER_SKILLS_TO_LEARN);
        } else {
            player.sendPacket(asl);
        }
    }

    /**
     * Perform a simple check for current player and skill.<br>
     * Takes the needed SP if the skill require it and all requirements are meet.<br>
     * Consume required items if the skill require it and all requirements are meet.
     * @param player the skill learning player.
     * @param trainer the skills teaching Npc.
     * @param skillLearn the skill to be learn.
     * @return {@code true} if all requirements are meet, {@code false} otherwise.
     */
    private boolean checkPlayerSkill(Player player, Npc trainer, SkillLearn skillLearn) {
        if ((skillLearn != null) && (skillLearn.getSkillId() == id) && (skillLearn.getSkillLevel() == level)) {
            // Hack check.
            if (skillLearn.getGetLevel() > player.getLevel()) {
                player.sendPacket(SystemMessageId.YOU_DO_NOT_MEET_THE_SKILL_LEVEL_REQUIREMENTS);
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        player + ", level " + player.getLevel() + " is requesting skill Id: " + id + " level " + level
                                + " without having minimum required level, " + skillLearn.getGetLevel() + "!",
                        IllegalActionPunishmentType.NONE);
                return false;
            }

            // First it checks that the skill require SP and the player has enough SP to learn it.
            final int levelUpSp = skillLearn.getCalculatedLevelUpSp(player.getPlayerClass(), player.getLearningClass());
            if ((levelUpSp > 0) && (levelUpSp > player.getSp())) {
                player.sendPacket(SystemMessageId.YOU_DO_NOT_HAVE_ENOUGH_SP_TO_LEARN_THIS_SKILL);
                showSkillList(trainer, player);
                return false;
            }

            if (!PlayerConfig.DIVINE_SP_BOOK_NEEDED && (id == CommonSkill.DIVINE_INSPIRATION.getId())) {
                return true;
            }

            // Check for required skills.
            if (!skillLearn.getPreReqSkills().isEmpty()) {
                for (SkillHolder skill : skillLearn.getPreReqSkills()) {
                    if (player.getSkillLevel(skill.getSkillId()) < skill.getSkillLevel()) {
                        if (skill.getSkillId() == CommonSkill.ONYX_BEAST_TRANSFORMATION.getId()) {
                            player.sendPacket(
                                    SystemMessageId
                                            .YOU_MUST_LEARN_THE_ONYX_BEAST_SKILL_BEFORE_YOU_CAN_ACQUIRE_FURTHER_SKILLS);
                        } else {
                            player.sendPacket(
                                    SystemMessageId
                                            .YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
                        }

                        return false;
                    }
                }
            }

            // Check for required items.
            if (!skillLearn.getRequiredItems().isEmpty()) {
                // Then checks that the player has all the items.
                long reqItemCount = 0;
                for (ItemHolder item : skillLearn.getRequiredItems()) {
                    reqItemCount = player.getInventory().getInventoryItemCount(item.getId(), -1);
                    if (reqItemCount < item.getCount()) {
                        // Player doesn't have required item.
                        player.sendPacket(
                                SystemMessageId
                                        .YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
                        showSkillList(trainer, player);
                        return false;
                    }
                }

                // If the player has all required items, they are consumed.
                for (ItemHolder itemIdCount : skillLearn.getRequiredItems()) {
                    if (!player.destroyItemByItemId(
                            ItemProcessType.FEE, itemIdCount.getId(), itemIdCount.getCount(), trainer, true)) {
                        PunishmentManager.handleIllegalPlayerAction(
                                player,
                                "Somehow " + player + ", level " + player.getLevel() + " lose required item Id: "
                                        + itemIdCount.getId() + " to learn skill while learning skill Id: " + id
                                        + " level " + level + "!",
                                IllegalActionPunishmentType.NONE);
                    }
                }
            }

            // If the player has SP and all required items then consume SP.
            if (levelUpSp > 0) {
                player.setSp(player.getSp() - levelUpSp);
                player.updateUserInfo();
            }

            return true;
        }

        return false;
    }

    /**
     * Add the skill to the player and makes proper updates.
     * @param player the player acquiring a skill.
     * @param trainer the Npc teaching a skill.
     * @param skill the skill to be learn.
     */
    private void giveSkill(Player player, Npc trainer, Skill skill) {
        // Send message.
        final SystemMessage sm = new SystemMessage(SystemMessageId.YOU_HAVE_EARNED_S1_2);
        sm.addSkillName(skill);
        player.sendPacket(sm);

        player.sendPacket(new AcquireSkillDone());
        player.addSkill(skill, true);
        player.sendSkillList();

        player.updateShortcuts(id, level);
        showSkillList(trainer, player);

        // If skill is expand type then sends packet:
        if ((id >= 1368) && (id <= 1372)) {
            player.sendPacket(new ExStorageMaxCount(player));
        }

        // Notify scripts of the skill learn.
        if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_SKILL_LEARN, trainer)) {
            EventDispatcher.getInstance()
                    .notifyEventAsync(
                            OnPlayerSkillLearn.builder()
                                    .trainer(trainer)
                                    .player(player)
                                    .skill(skill)
                                    .acquireType(skillType)
                                    .build(),
                            trainer);
        }
    }

    /**
     * Wrapper for returning the skill list to the player after it's done with current skill.
     * @param trainer the Npc which the {@code player} is interacting
     * @param player the active character
     */
    private void showSkillList(Npc trainer, Player player) {
        if ((skillType == AcquireSkillType.TRANSFORM)
                || (skillType == AcquireSkillType.SUBCLASS)
                || (skillType == AcquireSkillType.TRANSFER)) {
            // Managed in Datapack.
            return;
        }

        if (trainer instanceof Fisherman) {
            Fisherman.showFishSkillList(player);
        } else {
            Folk.showSkillList(player, trainer, player.getLearningClass());
        }
    }

    /**
     * Verify if the player can transform.
     * @param player the player to verify
     * @return {@code true} if the player meets the required conditions to learn a transformation, {@code false} otherwise
     */
    public static boolean canTransform(Player player) {
        if (PlayerConfig.ALLOW_TRANSFORM_WITHOUT_QUEST) {
            return true;
        }

        final QuestState qs = player.getQuestState("Q00136_MoreThanMeetsTheEye");
        return (qs != null) && qs.isCompleted();
    }
}
