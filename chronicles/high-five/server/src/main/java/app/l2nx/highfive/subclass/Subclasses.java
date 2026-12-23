/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.character.view.StatusIconsShown;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.SummonEffectTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.player.SubClassHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.inventory.view.StorageLimitsShown;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionCancel;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillSaves;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.shortcut.view.ShortcutsShown;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.view.CooldownsShown;
import app.l2nx.highfive.subclass.model.ClassSet;
import app.l2nx.highfive.subclass.view.ClassesShown;
import app.l2nx.highfive.subclass.view.ClassesShown.ShownClass;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/**
 * The subclasses of a character: a new one, another one in play, another one in the place of one it has. Each action
 * finishes the work that waits for the player before it decides: that may hurt or transform the player, and its
 * experience was earned by the class still in play.
 */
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

    public static ClassesShown shown(Player player) {
        final ClassSet classes = classes(player);
        final List<ShownClass> shown = new ArrayList<>();
        shown.add(new ShownClass(
                PlayedClasses.BASE_INDEX,
                PlayerClass.getPlayerClass(classes.getBase()),
                player.getStat().getBaseLevel()));
        classes.getAll()
                .forEach((index, subclass) ->
                        shown.add(new ShownClass(index, subclass.getPlayerClass(), subclass.getLevel())));
        return new ClassesShown(player.getPlayerClass(), player.getRace(), shown);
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
            ClassTransfers.apply(player, baseClassId);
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

    /**
     * Puts the subclass at the first free index and the character into it.
     *
     * @return {@code false} when nothing changed
     */
    public static boolean add(Player player, int classId) {
        MassWork.finish(player);
        final ClassSet classes = classes(player);
        if (!mayPlay(player, classId) || (classes.getAll().size() >= PlayerConfig.MAX_SUBCLASS)) {
            return false;
        }
        final int classIndex = firstFreeIndex(classes);
        final Collection<Skill> skills = firstSkillsOf(classId);
        step(player, classIndex, () -> put(player, classIndex, classId, skills));
        return true;
    }

    /**
     * Another subclass in the place of the one at the index, and the character into it.
     *
     * @return {@code false} when nothing changed
     */
    public static boolean replace(Player player, int classIndex, int classId) {
        MassWork.finish(player);
        final SubClassHolder replaced = classes(player).get(classIndex);
        if ((replaced == null) || !mayPlay(player, classId)) {
            return false;
        }
        final Collection<Skill> skills = firstSkillsOf(classId);
        // In the same step of the world: a save in between would leave the new class with the items of the old one.
        EventDispatcher.getInstance().notifyEvent(new OnPlayerProfessionCancel(player, replaced.getId()), player);
        step(player, classIndex, () -> {
            // After leaving: what the class in play leaves is kept under its index, which may be this one.
            forget(player, classIndex);
            put(player, classIndex, classId, skills);
        });
        return true;
    }

    /** @return {@code false} when nothing changed */
    public static boolean change(Player player, int classIndex) {
        MassWork.finish(player);
        final ClassSet classes = classes(player);
        final SubClassHolder subclass = classes.get(classIndex);
        if ((subclass == null) && (classIndex != PlayedClasses.BASE_INDEX)) {
            return false;
        }
        if (!mayPlay(player, subclass == null ? classes.getBase() : subclass.getId())) {
            return false;
        }
        step(player, classIndex, () -> {});
        return true;
    }

    private static int firstFreeIndex(ClassSet classes) {
        int classIndex = PlayedClasses.BASE_INDEX + 1;
        while (classes.get(classIndex) != null) {
            classIndex++;
        }
        return classIndex;
    }

    /** Asked before anything changes: a change that stops halfway would be stored like that. */
    private static boolean mayPlay(Player player, int classId) {
        return !classes(player).isChanging() && (player.getTransformation() == null) && ClassTransfers.isKnown(classId);
    }

    /** What a subclass can do when it begins, at level 40. */
    private static Collection<Skill> firstSkillsOf(int classId) {
        final Map<Integer, Skill> best = new HashMap<>();
        for (SkillLearn learn : SkillTreeData.getInstance()
                .getCompleteClassSkillTree(PlayerClass.getPlayerClass(classId))
                .values()) {
            if (learn.getGetLevel() <= 40) {
                final Skill skill = SkillData.getInstance().getSkill(learn.getSkillId(), learn.getSkillLevel());
                best.merge(skill.getId(), skill, (one, other) -> one.getLevel() > other.getLevel() ? one : other);
            }
        }
        return best.values();
    }

    private static void put(Player player, int classIndex, int classId, Collection<Skill> skills) {
        final SubClassHolder subclass = new SubClassHolder();
        subclass.setPlayerClass(classId);
        subclass.setClassIndex(classIndex);
        classes(player).put(subclass);
        LearnedSkills.learn(player, classIndex, skills);
    }

    private static void forget(Player player, int classIndex) {
        classes(player).remove(classIndex);
        LearnedSkills.forgetClass(player, classIndex);
        SkillSaves.forgetClass(player, classIndex);
        SummonEffectTable.getInstance().forgetClass(player, classIndex);
        Shortcuts.forgetClass(player, classIndex);
        PlayerLifecycles.current().classRemoved(player, classIndex);
    }

    /** @param between what happens to the classes while the character is in none of them */
    private static void step(Player player, int classIndex, Runnable between) {
        final ClassSet classes = classes(player);
        classes.setChanging(true);
        try {
            leave(player);
            between.run();
            enter(player, classIndex);
        } finally {
            classes.setChanging(false);
        }
        ClassTransfers.announce(player);
    }

    /** Ends what the class in play began, and keeps what it gets back. */
    private static void leave(Player player) {
        // Item skills go before saving: the worn items can differ next time this class is chosen.
        for (Item item : player.getInventory().getAugmentedItems()) {
            if (item.isEquipped()) {
                item.getAugmentation().removeBonus(player);
            }
        }

        player.abortCast();

        if (player.isChannelized()) {
            player.getSkillChannelized().abortChannelization();
        }

        SkillSaves.leave(player);
        Cooldowns.endOfSkills(player);
        player.dropCharges();
        if (player.hasServitor()) {
            player.getSummon().unSummon(player);
        }
    }

    private static void enter(Player player, int classIndex) {
        final ClassSet classes = classes(player);
        ClassTransfers.become(
                player,
                classIndex == PlayedClasses.BASE_INDEX
                        ? classes.getBase()
                        : classes.get(classIndex).getId());
        classes.setIndex(classIndex);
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
    }
}
