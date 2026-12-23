/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.character.view.StatusIconsShown;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.player.SubClassHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.inventory.view.StorageLimitsShown;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionCancel;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillSaves;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.shortcut.view.ShortcutsShown;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.view.CooldownsShown;
import app.l2nx.highfive.subclass.model.ClassSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/** The subclasses of a character: a new one, another one in play, another one in the place of one it has. */
@Slf4j
public final class Subclasses {
    private Subclasses() {}

    static ClassSet classes(Player player) {
        if (ClassSet.KEY.get(player) == null) {
            ClassSet.KEY.attach(player, new ClassSet());
        }
        return ClassSet.KEY.get(player);
    }

    public static PlayedClasses of(Player player) {
        return classes(player);
    }

    public static void setBase(Player player, int classId) {
        classes(player).setBase(classId);
    }

    /**
     * @param activeClassId the class in play as it is stored
     * @param classIndex the index of the subclass that is of this class, 0 when there is none
     */
    public static void load(
            Player player, int baseClassId, int activeClassId, int classIndex, List<CharacterSubclass> stored) {
        final ClassSet classes = classes(player);
        classes.setBase(baseClassId);
        for (CharacterSubclass row : stored) {
            final SubClassHolder subClass = new SubClassHolder();
            subClass.setPlayerClass(row.classId());
            subClass.setLevel((byte) row.level());
            subClass.setExp(row.exp());
            subClass.setSp(row.sp());
            subClass.setClassIndex(row.id().classIndex());

            classes.put(subClass);
        }
        if ((activeClassId != baseClassId) && (classIndex == PlayedClasses.BASE_INDEX)) {
            // It learns the skills of the class, and the stored ones are read later and win.
            LearnedSkills.load(player, Map.of());
            ClassTransfers.transfer(player, baseClassId);
            log.warn("{} reverted to base class. Possibly has tried a relogin exploit while subclassing.", player);
            return;
        }
        classes.setIndex(classIndex);
        classes.setActive(activeClassId);
    }

    public static List<CharacterSubclass> rows(Player player) {
        final Collection<SubClassHolder> subclasses = classes(player).getAll().values();
        final List<CharacterSubclass> rows = new ArrayList<>(subclasses.size());
        for (SubClassHolder subClass : subclasses) {
            rows.add(CharacterSubclass.builder()
                    .id(new CharacterSubclass.Key(player.getCharacterId(), subClass.getClassIndex()))
                    .classId(subClass.getId())
                    .exp(subClass.getExp())
                    .sp(subClass.getSp())
                    .level(subClass.getLevel())
                    .build());
        }
        return rows;
    }

    public static boolean add(Player player, int classId, int classIndex) {
        final ClassSet classes = classes(player);
        if (classes.isChanging()) {
            return false;
        }

        classes.setChanging(true);

        try {
            if ((player.getTotalSubClasses() == PlayerConfig.MAX_SUBCLASS) || (classIndex == 0)) {
                return false;
            }

            if (classes.get(classIndex) != null) {
                return false;
            }

            final SubClassHolder newClass = new SubClassHolder();
            newClass.setPlayerClass(classId);
            newClass.setClassIndex(classIndex);

            final PlayerClass subTemplate = PlayerClass.getPlayerClass(classId);
            final Map<Integer, SkillLearn> skillTree =
                    SkillTreeData.getInstance().getCompleteClassSkillTree(subTemplate);
            final Map<Integer, Skill> prevSkillList = new HashMap<>();
            for (SkillLearn skillInfo : skillTree.values()) {
                if (skillInfo.getGetLevel() <= 40) {
                    final Skill prevSkill = prevSkillList.get(skillInfo.getSkillId());
                    final Skill newSkill =
                            SkillData.getInstance().getSkill(skillInfo.getSkillId(), skillInfo.getSkillLevel());
                    if ((prevSkill != null) && (prevSkill.getLevel() > newSkill.getLevel())) {
                        continue;
                    }

                    prevSkillList.put(newSkill.getId(), newSkill);
                }
            }

            classes.put(newClass);
            LearnedSkills.forgetClass(player, classIndex);
            LearnedSkills.learn(player, classIndex, prevSkillList.values());

            return true;
        } finally {
            classes.setChanging(false);
        }
    }

    /** On an exception the player is reverted to the base class. */
    public static boolean replace(Player player, int classIndex, int newClassId) {
        final ClassSet classes = classes(player);
        MassWork.finish(player);
        final SubClassHolder subClass = classes.get(classIndex);
        if (subClass == null) {
            return false;
        }

        if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_PROFESSION_CANCEL, player)) {
            EventDispatcher.getInstance()
                    .notifyEventAsync(new OnPlayerProfessionCancel(player, subClass.getId()), player);
        }

        classes.remove(classIndex);
        forget(player, classIndex);

        return add(player, newClassId, classIndex);
    }

    private static void forget(Player player, int classIndex) {
        LearnedSkills.forgetClass(player, classIndex);
        SkillSaves.forgetClass(player, classIndex);
        Shortcuts.forgetClass(player, classIndex);
        PlayerLifecycles.current().classRemoved(player, classIndex);
    }

    /** @return {@code false} when the character keeps the class it has */
    public static boolean change(Player player, int classIndex) {
        final ClassSet classes = classes(player);
        if (classes.isChanging()) {
            return false;
        }

        classes.setChanging(true);

        try {
            // Its experience was earned by the class that is active still.
            MassWork.finish(player);
            if (player.getTransformation() != null) {
                return false;
            }

            // Item skills go before saving: the worn items can differ next time this class is chosen.
            for (Item item : player.getInventory().getAugmentedItems()) {
                if ((item != null) && item.isEquipped()) {
                    item.getAugmentation().removeBonus(player);
                }
            }

            player.abortCast();

            if (player.isChannelized()) {
                player.getSkillChannelized().abortChannelization();
            }

            final int leftClassIndex = classes.getIndex();
            final List<CharacterSkillSave> leftSkillSaves = SkillSaves.ofLeaving(player);

            Cooldowns.endOfSkills(player);

            player.dropCharges();

            if (player.hasServitor()) {
                player.getSummon().unSummon(player);
            }

            if (classIndex == PlayedClasses.BASE_INDEX) {
                ClassTransfers.become(player, classes.getBase());
            } else {
                try {
                    ClassTransfers.become(player, classes.get(classIndex).getId());
                } catch (Exception e) {
                    log.warn(
                            "Could not switch {}'s sub class to class index {}: {}",
                            player.getName(),
                            classIndex,
                            e.getMessage(),
                            e);
                    return false;
                }
            }

            classes.setIndex(classIndex);
            SkillSaves.keep(player, leftClassIndex, leftSkillSaves);
            player.setLearningClass(player.getPlayerClass());

            if (player.isInParty()) {
                player.getParty().recalculatePartyLevel();
            }

            player.getAutoUseSettings().clearAutoSkills();
            player.getAutoUseSettings().clearAutoBuffs();
            for (Skill oldSkill : player.getAllSkills()) {
                player.removeSkill(oldSkill, false, true);
            }

            player.stopAllEffectsExceptThoseThatLastThroughDeath();
            player.stopAllEffectsNotStayOnSubclassChange();
            player.getEffectList().stopAllToggles();
            player.stopCubics();

            player.restoreDeathPenaltyBuffLevel();

            LearnedSkills.restore(player);
            player.rewardSkills();
            player.regiveTemporarySkills();
            player.getInventory().applyItemSkills();

            player.restoreEffects();

            player.getPort().emit(StatusIconsShown.of(player));

            final QuestState st = player.getQuestState("Q00422_RepentYourSins");
            if (st != null) {
                st.exitQuest(true);
            }

            PlayerLifecycles.current().classChanged(player);
            if (player.getCurrentHp() > player.getMaxHp()) {
                player.setCurrentHp(player.getMaxHp());
            }

            if (player.getCurrentMp() > player.getMaxMp()) {
                player.setCurrentMp(player.getMaxMp());
            }

            if (player.getCurrentCp() > player.getMaxCp()) {
                player.setCurrentCp(player.getMaxCp());
            }

            player.refreshOverloaded();
            player.refreshExpertisePenalty();
            player.broadcastUserInfo();

            player.setExpBeforeDeath(0);

            player.getPort().emit(ShortcutsShown.of(player));
            Replication.emit(player, GestureShown.of(player, GestureShown.LEVEL_UP));
            player.tell(CooldownsShown.of(player));
            player.tell(StorageLimitsShown.of(player));
            return true;
        } finally {
            classes.setChanging(false);
        }
    }
}
