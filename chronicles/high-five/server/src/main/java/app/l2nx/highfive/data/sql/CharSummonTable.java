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
package app.l2nx.highfive.data.sql;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.highfive.character.StoredServitors;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.SummonAnimation;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pet.SummonSettings;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import app.l2nx.highfive.repository.pet.model.PetSkillSave;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * @author Nyaran
 */
@Slf4j
@Component
@SingleWriter
public class CharSummonTable {
    private static CharSummonTable instance;

    // owner objectId -> pet control item objectId
    private final Int2IntMap pets = new Int2IntOpenHashMap();
    // owner objectId -> servitor summon skill id
    private final Int2IntMap servitors = new Int2IntOpenHashMap();

    private final PetRepository petRepository;
    private final CharacterSummonRepository summonRepository;

    public CharSummonTable(PetRepository petRepository, CharacterSummonRepository summonRepository) {
        this.petRepository = petRepository;
        this.summonRepository = summonRepository;
        instance = this;
    }

    public boolean hasPet(int ownerId) {
        WorldPartition.assertOwner();
        return pets.containsKey(ownerId);
    }

    public boolean hasServitor(int ownerId) {
        WorldPartition.assertOwner();
        return servitors.containsKey(ownerId);
    }

    public void setPetRestored(Player owner, int controlObjectId, boolean restore) {
        WorldPartition.assertOwner();
        if (!restore) {
            pets.remove(owner.getObjectId());
            return;
        }

        pets.put(owner.getObjectId(), controlObjectId);
        // A servitor that has missed its return would come back in place of the pet.
        if (servitors.containsKey(owner.getObjectId())) {
            removeServitor(owner);
        }
    }

    @StartupPass
    public void init() {
        WorldPartition.assertOwner();
        final SummonSettings settings = GameSettings.SUMMON.get();
        if (settings.servitorReturns()) {
            summonRepository
                    .findAll()
                    .forEach(summon -> servitors.put(
                            IdManager.getInstance().handleOf(summon.id().characterId()),
                            summon.id().summonSkillId()));
        }

        if (settings.petReturns()) {
            pets.putAll(petRepository.findRestorable());
        }
    }

    public void removeServitor(Player player) {
        WorldPartition.assertOwner();
        servitors.remove(player.getObjectId());
        StoredServitors.forget(player);
    }

    public void restorePet(Player player) {
        WorldPartition.assertOwner();
        final Item item = player.getInventory().getItemByObjectId(pets.get(player.getObjectId()));
        if (item == null) {
            log.warn("Null pet summoning item for: {}", player);
            return;
        }

        final PetData petData = PetDataTable.getInstance().getPetDataByItemId(item.getId());
        if (petData == null) {
            log.warn("Null pet data for: {} and summoning item: {}", player, item);
            return;
        }

        if (Pet.endWhenItsBodyIsGone(player, item)) {
            return;
        }

        final NpcTemplate npcTemplate = NpcData.getInstance().getTemplate(petData.getNpcId());
        if (npcTemplate == null) {
            log.warn("Null pet NPC template for: {} and pet Id:{}", player, petData.getNpcId());
            return;
        }

        final Pet pet = Pet.spawnPet(npcTemplate, player, item);
        if (pet == null) {
            log.warn("Null pet instance for: {} and pet NPC template:{}", player, npcTemplate);
            return;
        }

        SummonAnimation.show(pet);
        pet.setTitle(player.getName());

        if (!pet.isRespawned()) {
            Health.fillHpMp(pet);
            pet.getStat().setExp(pet.getExpForThisLevel());
            pet.setCurrentFed(pet.getMaxFed());
        }

        pet.setRunning();

        if (!pet.isRespawned()) {
            pet.storeMe();
        }

        item.setEnchantLevel(pet.getLevel());
        player.setPet(pet);
        pet.spawnMe();
        pet.startFeed();
        pet.setFollowStatus(true);
        pet.broadcastStatusUpdate();
    }

    public void restoreServitor(Player player) {
        WorldPartition.assertOwner();
        final int skillId = servitors.get(player.getObjectId());
        final CharacterSummon stored = StoredServitors.find(player, skillId);
        if (stored == null) {
            return;
        }

        final Skill skill = SkillData.getInstance().getSkill(skillId, player.getSkillLevel(skillId));
        if (skill == null) {
            removeServitor(player);
            return;
        }

        skill.applyEffects(player, player);

        if (player.hasServitor()) {
            final Servitor summon = player.getSummon().asServitor();
            Health.setHp(summon, stored.currentHp());
            Health.setMp(summon, stored.currentMp());
            summon.setLifeTimeRemaining((int) stored.lifeRemainingMs());
        }
    }

    public void saveSummon(Servitor summon) {
        WorldPartition.assertOwner();
        if ((summon == null) || (summon.getLifeTimeRemaining() <= 0)) {
            return;
        }

        final Player owner = summon.getOwner();
        final int skillId = summon.getReferenceSkill();
        // One of another skill has missed its return, and after a restart it could come back in place of this one.
        if (servitors.getOrDefault(owner.getObjectId(), skillId) != skillId) {
            StoredServitors.forget(owner);
        }

        servitors.put(owner.getObjectId(), skillId);
        final CharacterSummon row = CharacterSummon.builder()
                .id(new CharacterSummon.Key(owner.getCharacterId(), skillId))
                .currentHp((int) Math.round(summon.getCurrentHp()))
                .currentMp((int) Math.round(summon.getCurrentMp()))
                .lifeRemainingMs(summon.getLifeTimeRemaining())
                .build();
        StoredServitors.keep(owner, row);
    }

    /** @param savedAt the pet's {@code effectsSavedAtGameMs} */
    public static Optional<StoredEffect> toStoredEffect(PetSkillSave save, Long savedAt, int ownerId) {
        WorldPartition.assertOwner();
        return StoredEffectRows.readAnchors(
                save.endsAtGameMs(), save.tickOriginGameMs(), savedAt, ownerId, save.skillId());
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static CharSummonTable getInstance() {
        WorldPartition.assertOwner();
        final CharSummonTable current = instance;
        if (current == null) {
            throw new IllegalStateException("CharSummonTable is used before the Spring context created it.");
        }
        return current;
    }
}
