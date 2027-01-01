/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.entity.actor.instance;

import static app.l2nx.highfive.repository.LegacyValues.textOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.Resurrections;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.holders.PetLevelData;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.sql.StoredEffectRows;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.GameMasterStates;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.stat.PetStat;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pet.PetInventory;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.replication.view.NpcStateChanged;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.repository.pet.model.PetSkillSave;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class Pet extends Summon {
    /** States of the client: a pet that starves, and one that eats again. */
    private static final int HUNGRY = 0x64;

    private static final int FED = 0x65;

    int currentFed;

    final PetInventory inventory;

    private final int controlObjectId;

    private boolean respawned;

    private final boolean mountable;

    private ScheduledFuture<?> feedTask;
    private PetData data;
    private PetLevelData leveldata;

    private long expBeforeDeath = 0;
    // Wall time, null while it lives.
    private Instant diedAt;

    private int curWeightPenalty = 0;

    public Pet(NpcTemplate template, Player owner, Item control) {
        this(template, owner, control, (byte)
                (template.getDisplayId() == 12564 ? owner.getLevel() : template.getLevel()));
    }

    public Pet(NpcTemplate template, Player owner, Item control, byte level) {
        super(template, owner);
        setInstanceType(InstanceType.Pet);

        controlObjectId = control.getObjectId();
        getStat().setLevel((byte) Math.max(level, PetDataTable.getInstance().getPetMinLevel(template.getId())));
        inventory = new PetInventory(this);
        inventory.restore();

        final int npcId = template.getId();
        mountable = PetDataTable.isMountable(npcId);
        getPetData();
        getPetLevelData();
    }

    /** A dead pet waits in the world for its master, who comes back as another object. */
    @Override
    public void setOwner(Player owner) {
        WorldPartition.assertOwner();
        super.setOwner(owner);
        inventory.hide();
    }

    public int getCurrentFed() {
        WorldPartition.assertOwner();
        return currentFed;
    }

    @Override
    public PetInventory getInventory() {
        WorldPartition.assertOwner();
        return inventory;
    }

    @Override
    public int getControlObjectId() {
        WorldPartition.assertOwner();
        return controlObjectId;
    }

    public boolean isRespawned() {
        WorldPartition.assertOwner();
        return respawned;
    }

    @Override
    public boolean isMountable() {
        WorldPartition.assertOwner();
        return mountable;
    }

    public PetLevelData getPetLevelData() {
        WorldPartition.assertOwner();
        if (leveldata == null) {
            leveldata = PetDataTable.getInstance()
                    .getPetLevelData(getTemplate().getId(), getStat().getLevel());
        }

        return leveldata;
    }

    public PetData getPetData() {
        WorldPartition.assertOwner();
        if (data == null) {
            data = PetDataTable.getInstance().getPetData(getTemplate().getId());
        }

        return data;
    }

    public void setPetData(PetLevelData value) {
        WorldPartition.assertOwner();
        leveldata = value;
    }

    class FeedTask implements Runnable {
        @Override
        public void run() {
            try {
                if ((getOwner() == null)
                        || !getOwner().hasSummon()
                        || (getOwner().getSummon().getObjectId() != getObjectId())) {
                    stopFeed();
                    return;
                }

                setCurrentFed(currentFed > getFeedConsume() ? currentFed - getFeedConsume() : 0);
                broadcastStatusUpdate();

                if (isUncontrollable()) {
                    if (ClockBridge.random().nextInt(100) < 30) {
                        // Owl Monk remove PK.
                        if ((getTemplate().getId() == 16050) && (getOwner() != null)) {
                            Kills.setMurders(
                                    getOwner(),
                                    Math.max(
                                            0,
                                            Kills.murders(getOwner())
                                                    - ClockBridge.random().nextInt(1, 7)));
                        }

                        tell(MessageKey.STARVING_GRUMPY_AND_FED_UP_YOUR_PET_HAS_LEFT);
                        unSummon(getOwner());
                        stopFeed();
                        return;
                    }

                    tell(MessageKey.YOUR_PET_SERVITOR_IS_UNRESPONSIVE_AND_WILL_NOT_OBEY_ANY_ORDERS);
                    return;
                }

                final Set<Integer> foodIds = getPetData().getFood();
                if (foodIds.isEmpty()) {
                    if (isHungry()) {
                        tell(MessageKey.YOUR_PET_IS_VERY_HUNGRY_PLEASE_BE_CAREFUL);
                    }
                    return;
                }

                Item food = null;
                for (int id : foodIds) {
                    food = inventory.getItemByItemId(id);
                    if (food != null) {
                        break;
                    }
                }

                if ((food != null) && isHungry()) {
                    final IItemHandler handler = ItemHandler.getInstance().getHandler(food.getEtcItem());
                    if (handler != null) {
                        final MessageShownBuilder sm =
                                MessageShown.builder(MessageKey.YOUR_PET_WAS_HUNGRY_SO_IT_ATE_S1);
                        sm.item(food.getId());
                        tell(sm.build());
                        handler.onItemUse(Pet.this, food, false);
                    }
                }

                if (isUncontrollable()) {
                    tell(MessageKey.YOUR_PET_IS_STARVING_AND_WILL_NOT_OBEY_UNTIL_IT_GETS_IT_S_FOOD_FEED_YOUR_PET);
                }
            } catch (Exception e) {
                log.error("Pet [ObjectId: {}] a feed task error has occurred", getObjectId(), e);
            }
        }

        private int getFeedConsume() {
            return isAttackingNow()
                    ? getPetLevelData().getPetFeedBattle()
                    : getPetLevelData().getPetFeedNormal();
        }
    }

    /**
     * The master was away when the time of the body ran out, or the server was: the pet goes now, and its items to the
     * master, unless another pet is there to carry them.
     *
     * @return whether it has
     */
    public static boolean endWhenItsBodyIsGone(Player master, Item control) {
        WorldPartition.assertOwner();
        final PetEntity kept = control.getPet();
        if ((kept == null) || (kept.diedAt() == null)) {
            return false;
        }
        // An operator may have taken the pet out of the data: nobody could enter the world with its item any more.
        final PetData data = PetDataTable.getInstance().getPetDataByItemId(control.getId());
        final NpcTemplate template = data == null ? null : NpcData.getInstance().getTemplate(data.getNpcId());
        if ((template == null) || leftOfTheBody(template, kept.diedAt()).isPositive()) {
            return false;
        }

        if (ItemTransfers.take(ItemProcessType.DESTROY, master, control, 1, null)) {
            master.tell(Items.lost(control.getId(), 1));
        }
        PetInventory.giveWithoutControlItem(master);
        master.tell(ServerText.PET_BODY_DISAPPEARED);
        return true;
    }

    private static Duration leftOfTheBody(NpcTemplate template, Instant diedAt) {
        return Duration.between(
                Instant.ofEpochMilli(ClockBridge.wallMillis()), diedAt.plusSeconds(template.getCorpseTime()));
    }

    /** The body begins or goes on to lie for what is left of its time. */
    void lieDown() {
        DecayTaskManager.getInstance().add(this, leftOfTheBody(getTemplate(), diedAt));
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        super.onSpawn();
        if (isDead()) {
            lieDown();
        }
    }

    public static Pet spawnPet(NpcTemplate template, Player owner, Item control) {
        WorldPartition.assertOwner();
        final Pet existingPet = World.getPet(owner.getObjectId());
        if (existingPet != null) {
            existingPet.unSummon(owner);
        }

        final PetData data = PetDataTable.getInstance().getPetData(template.getId());
        final Pet pet = restore(control, template, owner);

        if (pet != null) {
            pet.setTitle(owner.getName());
            if (data.isSynchLevel() && (pet.getLevel() != owner.getLevel())) {
                final byte availableLevel = (byte) Math.min(data.getMaxLevel(), owner.getLevel());
                pet.getStat().setLevel(availableLevel);
                pet.getStat().setExp(pet.getStat().getExpForLevel(availableLevel));
            }

            World.addPet(owner.getObjectId(), pet);
        }

        return pet;
    }

    @Override
    public PetStat getStat() {
        WorldPartition.assertOwner();
        return (PetStat) super.getStat();
    }

    @Override
    public void initCharStat() {
        WorldPartition.assertOwner();
        setStat(new PetStat(this));
    }

    @Override
    public int getSummonType() {
        WorldPartition.assertOwner();
        return 2;
    }

    public Item getControlItem() {
        WorldPartition.assertOwner();
        return getOwner().getInventory().getItemByObjectId(controlObjectId);
    }

    public void setCurrentFed(int num) {
        WorldPartition.assertOwner();
        if (num <= 0) {
            tell(new NpcStateChanged(getObjectId(), HUNGRY));
        } else if ((currentFed <= 0) && (num > 0)) {
            tell(new NpcStateChanged(getObjectId(), FED));
        }

        currentFed = num > getMaxFed() ? getMaxFed() : num;
    }

    @Override
    public Item getActiveWeaponInstance() {
        WorldPartition.assertOwner();
        // Equipping puts an R_HAND item into the right hand slot, so the slot holds the only candidate.
        final Item weapon = inventory.getPaperdollItem(Inventory.PAPERDOLL_RHAND);
        return (weapon != null) && (weapon.getTemplate().getBodyPart() == BodyPart.R_HAND) ? weapon : null;
    }

    @Override
    public Weapon getActiveWeaponItem() {
        WorldPartition.assertOwner();
        final Item weapon = getActiveWeaponInstance();
        return weapon == null ? null : (Weapon) weapon.getTemplate();
    }

    @Override
    public Item getSecondaryWeaponInstance() {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public Weapon getSecondaryWeaponItem() {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public boolean useUp(ItemProcessType process, Item item, long count) {
        WorldPartition.assertOwner();
        return ItemTransfers.take(process, inventory, item, count, getOwner(), null);
    }

    @Override
    public boolean useUpFor(Skill skill) {
        WorldPartition.assertOwner();
        final Item item = inventory.getItemByItemId(skill.getItemConsumeId());
        final boolean used = (item != null) && useUp(ItemProcessType.NONE, item, skill.getItemConsumeCount());
        tell(
                used
                        ? Items.lost(skill.getItemConsumeId(), skill.getItemConsumeCount())
                        : MessageShown.of(MessageKey.INCORRECT_ITEM_COUNT));
        return used;
    }

    @Override
    public void deleteMe(Player owner) {
        WorldPartition.assertOwner();
        // Not when it leaves the world: its last save may still be to come, and writes what it holds.
        final boolean ownerLeft =
                WorldPartition.loadedCharacters().find(owner.getCharacterId()).orElse(null) != owner;
        if (ownerLeft) {
            // Their rows stay with the owner and load at the next login.
            inventory.discard();
        } else {
            inventory.transferItemsToOwner();
        }
        super.deleteMe(owner);
        if (ownerLeft) {
            // The control item knows when the pet has died: its master is told by the next login or call.
            World.removePet(owner.getObjectId());
        } else {
            destroyControlItem(owner, false);
            if (isDead()) {
                owner.tell(ServerText.PET_BODY_DISAPPEARED);
            }
        }
        CharSummonTable.getInstance().setPetRestored(getOwner(), getControlObjectId(), false);
    }

    @Override
    protected boolean die(Creature killer) {
        WorldPartition.assertOwner();
        final Player owner = getOwner();
        if ((owner != null) && !Duels.isInDuel(owner) && (!isInsideZone(ZoneId.PVP) || isInsideZone(ZoneId.SIEGE))) {
            deathPenalty();
        }

        if (!super.die(killer, true)) {
            return false;
        }

        stopFeed();
        tell(
                MessageKey
                        .THE_PET_HAS_BEEN_KILLED_IF_YOU_DON_T_RESURRECT_IT_WITHIN_24_HOURS_THE_PET_S_BODY_WILL_DISAPPEAR_ALONG_WITH_ALL_THE_PET_S_ITEMS);
        diedAt = Instant.ofEpochMilli(ClockBridge.wallMillis());
        lieDown();

        return true;
    }

    @Override
    public void doRevive() {
        WorldPartition.assertOwner();
        Resurrections.withdraw(getOwner());

        super.doRevive();

        diedAt = null;
        DecayTaskManager.getInstance().cancel(this);
        startFeed();
        if (!isHungry()) {
            setRunning();
        }

        getAI().setIntentionActive();
    }

    @Override
    public void doRevive(double revivePower) {
        WorldPartition.assertOwner();
        restoreExp(revivePower);
        doRevive();
    }

    public void destroyControlItem(Player owner, boolean evolve) {
        WorldPartition.assertOwner();
        World.removePet(owner.getObjectId());

        try {
            final Item controlItem = owner.getInventory().getItemByObjectId(controlObjectId);
            final ItemProcessType process = evolve ? ItemProcessType.FEE : ItemProcessType.DESTROY;
            final boolean taken = (controlItem != null) && ItemTransfers.take(process, owner, controlItem, 1, this);
            if (taken && !evolve) {
                owner.tell(Items.lost(controlItem.getId(), 1));
            }

            if (!taken) {
                log.warn("Couldn't destroy pet control item for {} pet: {} evolve: {}", owner, this, evolve);
            } else {
                owner.broadcastUserInfo();
            }
        } catch (Exception e) {
            log.warn("Error while destroying control item: {}", e.getMessage(), e);
        }
    }

    private static Pet restore(Item control, NpcTemplate template, Player owner) {
        final PetEntity row = control.getPet();
        if (row == null) {
            return template.isType("BabyPet")
                    ? new BabyPet(template, owner, control)
                    : new Pet(template, owner, control);
        }

        final Pet pet = template.isType("BabyPet")
                ? new BabyPet(template, owner, control, (byte) row.level())
                : new Pet(template, owner, control, (byte) row.level());

        pet.respawned = true;
        pet.setName(row.name());

        long exp = row.exp();
        final PetLevelData info = PetDataTable.getInstance().getPetLevelData(pet.getId(), pet.getLevel());

        // Avoids de-leveling when exp-per-level values changed.
        if ((info != null) && (exp < info.getPetMaxExp())) {
            exp = info.getPetMaxExp();
        }

        pet.getStat().setExp(exp);
        pet.getStat().setSp(row.sp());

        Health.setHp(pet, row.currentHp());
        Health.setMp(pet, row.currentMp());
        Health.setCp(pet, pet.getMaxCp());
        if (row.isDead()) {
            pet.vitals().setDead(true);
            // One that has died before the time was kept begins its time now.
            pet.diedAt = row.diedAt() == null ? Instant.ofEpochMilli(ClockBridge.wallMillis()) : row.diedAt();
        }

        pet.setCurrentFed(row.fed());
        return pet;
    }

    @Override
    public void setRestoreSummon(boolean value) {
        WorldPartition.assertOwner();
        restoreSummon = value;
        // Its owner leaves without it: a living one is stored when it is sent away, a dead one stays where it lies.
        if (value && isDead() && GameSettings.SUMMON.get().petReturns()) {
            CharSummonTable.getInstance().setPetRestored(getOwner(), getControlObjectId(), true);
        }
    }

    @Override
    public void storeMe() {
        WorldPartition.assertOwner();
        if (controlObjectId == 0) {
            // This is a summon, not a pet, don't store anything.
            return;
        }

        if (!GameSettings.SUMMON.get().petReturns()) {
            restoreSummon = false;
        }

        // First: a pet still listed here after a failure would keep its owner from calling another.
        CharSummonTable.getInstance().setPetRestored(getOwner(), getControlObjectId(), restoreSummon);

        final Item itemInst = getControlItem();
        if (itemInst != null) {
            itemInst.setPet(petRow(itemInst.getPet()));
        }

        respawned = true;

        if ((itemInst != null) && (itemInst.getEnchantLevel() != getStat().getLevel())) {
            itemInst.setEnchantLevel(getStat().getLevel());
        }
    }

    /**
     * The summoned pet's state onto its control item, for each save of its master: the master's last save comes before
     * the pet leaves.
     *
     * @param now the game time of the master's save
     */
    public void keepOnControlItem(long now) {
        WorldPartition.assertOwner();
        final Item control = getControlItem();
        if (control == null) {
            return;
        }

        final PetEntity row = petRow(control.getPet());
        control.setPet(GameSettings.SUMMON.get().effectsKept() ? withSkillSaves(row, effectsToStore(now), now) : row);
    }

    private static PetEntity withSkillSaves(PetEntity pet, Map<Skill, StoredEffect> effects, long now) {
        final List<PetSkillSave> saves = new ArrayList<>(effects.size());
        effects.forEach((skill, stored) -> saves.add(PetSkillSave.builder()
                .skillId(skill.getId())
                .skillLevel(skill.getLevel())
                .endsAtGameMs(StoredEffectRows.endsAt(stored, now))
                .tickOriginGameMs(StoredEffectRows.tickOrigin(stored, now))
                .build()));
        return pet.toBuilder()
                .skillSaves(saves)
                .effectsSavedAtGameMs(saves.isEmpty() ? null : now)
                .build();
    }

    // The control item carries the pet into its master's save; the skill saves kept stay until the pet stores its own.
    private PetEntity petRow(PetEntity kept) {
        return PetEntity.builder()
                .name(textOrNull(getName()))
                .level(getStat().getLevel())
                .currentHp((int) Math.round(getStatus().getCurrentHp()))
                .currentMp((int) Math.round(getStatus().getCurrentMp()))
                .exp(getStat().getExp())
                .sp(getStat().getSp())
                .fed(currentFed)
                .restore(restoreSummon)
                .diedAt(diedAt)
                .skillSaves(kept == null ? List.of() : kept.skillSaves())
                .effectsSavedAtGameMs(kept == null ? null : kept.effectsSavedAtGameMs())
                .build();
    }

    @Override
    public void storeEffect(boolean storeEffects) {
        WorldPartition.assertOwner();
        if (!GameSettings.SUMMON.get().effectsKept()) {
            return;
        }

        final Item control = getControlItem();
        if (control != null) {
            final long now = ClockBridge.gameMillis();
            final Map<Skill, StoredEffect> effects = storeEffects ? effectsToStore(now) : Map.of();
            control.setPet(withSkillSaves(control.getPet() == null ? petRow(null) : control.getPet(), effects, now));
        }
    }

    @Override
    public void restoreEffects() {
        WorldPartition.assertOwner();
        final Item control = getControlItem();
        final PetEntity kept = control == null ? null : control.getPet();
        if (kept == null) {
            return;
        }

        // Applied now: the next save drops the rows, so a later summon does not apply them again.
        control.setPet(kept.toBuilder()
                .skillSaves(List.of())
                .effectsSavedAtGameMs(null)
                .build());
        for (PetSkillSave save : kept.skillSaves()) {
            final Skill skill = SkillData.getInstance().getSkill(save.skillId(), save.skillLevel());
            if ((skill != null) && skill.hasEffects(EffectScope.GENERAL)) {
                CharSummonTable.toStoredEffect(save, kept.effectsSavedAtGameMs(), controlObjectId)
                        .ifPresent(stored -> skill.applyStoredEffects(this, stored));
            }
        }
    }

    public void stopFeed() {
        WorldPartition.assertOwner();
        if (feedTask == null) {
            return;
        }

        feedTask.cancel(false);
        feedTask = null;
    }

    public void startFeed() {
        WorldPartition.assertOwner();
        stopFeed();
        if (!isDead() && (getOwner().getSummon() == this)) {
            feedTask = WorldPartition.loop().scheduleAtFixedRate(new FeedTask(), 10000, 10000, TimeUnit.MILLISECONDS);
        }
    }

    @Override
    public void unSummon(Player owner) {
        WorldPartition.assertOwner();
        stopFeed();
        try {
            super.unSummon(owner);
        } finally {
            if (!isDead()) {
                if (inventory != null) {
                    inventory.deleteMe();
                }

                World.removePet(owner.getObjectId());
            }
        }
    }

    public void restoreExp(double restorePercent) {
        WorldPartition.assertOwner();
        if (expBeforeDeath > 0) {
            getStat().addExp(Math.round(((expBeforeDeath - getStat().getExp()) * restorePercent) / 100));
            expBeforeDeath = 0;
        }
    }

    private void deathPenalty() {
        final int level = getStat().getLevel();
        final double percentLost = (-0.07 * level) + 6.5;

        final long lostExp = Math.round(
                ((getStat().getExpForLevel(level + 1) - getStat().getExpForLevel(level)) * percentLost) / 100);

        expBeforeDeath = getStat().getExp();

        getStat().addExp(-lostExp);
    }

    @Override
    public void addExpAndSp(double addToExp, double addToSp) {
        WorldPartition.assertOwner();
        final RatesSettings.Pet pet = GameSettings.RATES.get().pet();
        if (getId() == 12564) {
            getStat().addExpAndSp(Math.round(addToExp * pet.sinEaterXp()), addToSp);
        } else {
            getStat().addExpAndSp(Math.round(addToExp * pet.xp()), addToSp);
        }
    }

    @Override
    public long getExpForThisLevel() {
        WorldPartition.assertOwner();
        return getStat().getExpForLevel(getLevel());
    }

    @Override
    public long getExpForNextLevel() {
        WorldPartition.assertOwner();
        return getStat().getExpForLevel(getLevel() + 1);
    }

    @Override
    public int getLevel() {
        WorldPartition.assertOwner();
        return getStat().getLevel();
    }

    public int getMaxFed() {
        WorldPartition.assertOwner();
        return getStat().getMaxFeed();
    }

    @Override
    public int getCriticalHit(Damageable target, Skill skill) {
        WorldPartition.assertOwner();
        return getStat().getCriticalHit(target, skill);
    }

    @Override
    public int getSkillLevel(int skillId) {
        WorldPartition.assertOwner();
        if (getKnownSkill(skillId) == null) {
            return 0;
        }

        final int level = getLevel();
        return level > 70 ? 7 + ((level - 70) / 5) : level / 10;
    }

    public void updateRefOwner(Player owner) {
        WorldPartition.assertOwner();
        final int oldOwnerId = getOwner().getObjectId();
        setOwner(owner);
        World.removePet(oldOwnerId);
        World.addPet(oldOwnerId, this);
    }

    public int getInventoryLimit() {
        WorldPartition.assertOwner();
        return GameSettings.PET.get().slots();
    }

    public void refreshOverloaded() {
        WorldPartition.assertOwner();
        if ((getInventory() == null) || (getOwner() == null)) {
            return;
        }

        final int maxLoad = getMaxLoad();
        if (maxLoad > 0) {
            final long weightproc = ((getCurrentLoad() - getBonusWeightPenalty()) * 1000) / maxLoad;
            int newWeightPenalty;
            if ((weightproc < 500) || GameMasterStates.isOnDiet(getOwner())) {
                newWeightPenalty = 0;
            } else if (weightproc < 666) {
                newWeightPenalty = 1;
            } else if (weightproc < 800) {
                newWeightPenalty = 2;
            } else if (weightproc < 1000) {
                newWeightPenalty = 3;
            } else {
                newWeightPenalty = 4;
            }

            if (curWeightPenalty != newWeightPenalty) {
                curWeightPenalty = newWeightPenalty;
                if (newWeightPenalty > 0) {
                    Skills.grant(
                            this,
                            SkillSource.WEIGHT,
                            List.of(SkillData.getInstance()
                                    .getSkill(CommonSkill.WEIGHT_PENALTY.getId(), newWeightPenalty)));
                    setOverloaded(getCurrentLoad() >= maxLoad);
                } else {
                    Skills.revoke(this, SkillSource.WEIGHT);
                    setOverloaded(false);
                }
            }
        }
    }

    @Override
    public void updateAndBroadcastStatus() {
        WorldPartition.assertOwner();
        if ((getInventory() != null) && (getOwner() != null)) {
            refreshOverloaded();
        }

        super.updateAndBroadcastStatus();
    }

    @Override
    public boolean isHungry() {
        WorldPartition.assertOwner();
        return currentFed
                < ((getPetData().getHungryLimit() / 100f) * getPetLevelData().getPetMaxFeed());
    }

    public boolean isUncontrollable() {
        WorldPartition.assertOwner();
        return currentFed <= 0;
    }

    @Override
    public int getWeapon() {
        WorldPartition.assertOwner();
        final Item weapon = inventory.getPaperdollItem(Inventory.PAPERDOLL_RHAND);
        return weapon != null ? weapon.getId() : 0;
    }

    @Override
    public int getArmor() {
        WorldPartition.assertOwner();
        final Item weapon = inventory.getPaperdollItem(Inventory.PAPERDOLL_CHEST);
        return weapon != null ? weapon.getId() : 0;
    }

    @Override
    public short getSoulShotsPerHit() {
        WorldPartition.assertOwner();
        return getPetLevelData().getPetSoulShot();
    }

    @Override
    public short getSpiritShotsPerHit() {
        WorldPartition.assertOwner();
        return getPetLevelData().getPetSpiritShot();
    }

    @Override
    public void setName(String name) {
        WorldPartition.assertOwner();
        final Item controlItem = getControlItem();
        if (controlItem != null) {
            if (controlItem.getCustomType2() == (name == null ? 1 : 0)) {
                controlItem.setCustomType2(name != null ? 1 : 0);
            }
        } else {
            log.warn("Pet control item null, for pet: {}", toString());
        }

        super.setName(name);
    }

    public boolean canEatFoodId(int itemId) {
        WorldPartition.assertOwner();
        return data.getFood().contains(itemId);
    }

    @Override
    public boolean isPet() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public Pet asPet() {
        WorldPartition.assertOwner();
        return this;
    }

    @Override
    public double getRunSpeed() {
        WorldPartition.assertOwner();
        return super.getRunSpeed() * (isUncontrollable() ? 0.5d : 1.0d);
    }

    @Override
    public double getWalkSpeed() {
        WorldPartition.assertOwner();
        return super.getWalkSpeed() * (isUncontrollable() ? 0.5d : 1.0d);
    }

    @Override
    public double getMovementSpeedMultiplier() {
        WorldPartition.assertOwner();
        return super.getMovementSpeedMultiplier() * (isUncontrollable() ? 0.5d : 1.0d);
    }

    @Override
    public double getMoveSpeed() {
        WorldPartition.assertOwner();
        if (isInsideZone(ZoneId.WATER)) {
            return isRunning() ? getSwimRunSpeed() : getSwimWalkSpeed();
        }

        return isRunning() ? getRunSpeed() : getWalkSpeed();
    }
}
