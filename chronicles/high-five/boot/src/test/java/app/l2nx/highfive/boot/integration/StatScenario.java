/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.henna.Hennas;
import app.l2nx.highfive.henna.model.DrawnHennas;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.pet.ServitorShares;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.ToDoubleBiFunction;
import java.util.stream.Collectors;

/**
 * A creature built from the real datapack by a recipe: its kind and the steps that changed its stats, written by id, so
 * new items and skills of the datapack leave it alone.
 */
final class StatScenario implements AutoCloseable {
    /** The numbers combat and the client read, caps and class balance included. */
    static final Map<String, ToDoubleBiFunction<Creature, Player>> GETTERS = new TreeMap<>(Map.ofEntries(
            Map.entry("maxHp", (creature, _) -> creature.getStat().getMaxHp()),
            Map.entry("maxMp", (creature, _) -> creature.getStat().getMaxMp()),
            Map.entry("maxCp", (creature, _) -> creature.getStat().getMaxCp()),
            Map.entry("shownMaxHp", (creature, _) -> creature.getMaxHp()),
            Map.entry("shownMaxMp", (creature, _) -> creature.getMaxMp()),
            Map.entry("pAtk", (creature, _) -> creature.getPAtk(null)),
            Map.entry("pAtkOnTarget", Creature::getPAtk),
            Map.entry("mAtk", (creature, target) -> creature.getMAtk(target, null)),
            Map.entry("pDef", (creature, _) -> creature.getPDef(null)),
            Map.entry("onTargetPDef", Creature::getPDef),
            Map.entry("mDef", (creature, target) -> creature.getMDef(target, null)),
            Map.entry("pAtkSpd", (creature, _) -> creature.getPAtkSpd()),
            Map.entry("mAtkSpd", (creature, _) -> creature.getMAtkSpd()),
            Map.entry("critical", (creature, target) -> creature.getCriticalHit(target, null)),
            Map.entry("magicCritical", (creature, target) -> creature.getStat().getMCriticalHit(target, null)),
            Map.entry("accuracy", (creature, _) -> creature.getAccuracy()),
            Map.entry("evasion", (creature, target) -> creature.getStat().getEvasionRate(target)),
            Map.entry("run", (creature, _) -> creature.getStat().getRunSpeed()),
            Map.entry("walk", (creature, _) -> creature.getStat().getWalkSpeed()),
            Map.entry("swim", (creature, _) -> creature.getStat().getSwimRunSpeed()),
            Map.entry("attackSpeed", (creature, _) -> creature.getStat().getAttackSpeedMultiplier()),
            Map.entry("moveSpeed", (creature, _) -> creature.getStat().getMovementSpeedMultiplier()),
            Map.entry("str", (creature, _) -> creature.getSTR()),
            Map.entry("dex", (creature, _) -> creature.getDEX()),
            Map.entry("con", (creature, _) -> creature.getCON()),
            Map.entry("int", (creature, _) -> creature.getINT()),
            Map.entry("wit", (creature, _) -> creature.getWIT()),
            Map.entry("men", (creature, _) -> creature.getMEN())));

    final Player owner;
    final Player target;
    final Creature creature;

    /** @param npcId the template of a creature that is not the player itself, else 0 */
    StatScenario(String kind, int classId, int level, int npcId) {
        owner = player(PlayerClass.getPlayerClass(classId), level);
        target = player(PlayerClass.getPlayerClass(classId), 1);
        // An item finds its owner through the world.
        World.addObject(owner);
        final NpcTemplate template = NpcData.getInstance().getTemplate(npcId);
        creature = switch (kind) {
            case "player" -> owner;
            case "servitor" -> new Servitor(template, owner);
            case "pet" ->
                new Pet(
                        template,
                        owner,
                        add(owner.getInventory(), PetDataTable.getInstance().getPetItemsByNpc(npcId)));
            case "monster" -> new Monster(template);
            case "raid" -> new RaidBoss(template);
            default -> throw new IllegalArgumentException(kind);
        };
        if (creature instanceof Summon summon) {
            owner.setPet(summon);
        }

        // A summon appears at a random spot, and some critical bonuses ask for the side of the target. 0, 0 is refused.
        creature.setXYZInvisible(1, 1, 0);
        target.setXYZInvisible(1, 1, 0);
    }

    /** @param line kind, class, level and template, then the steps, then the numbers, which the replay writes anew */
    static String replay(String line) {
        final String[] part = line.split("\\|");
        final String[] who = part[0].split(" ");
        try (StatScenario scenario = new StatScenario(who[0], number(who[1]), number(who[2]), number(who[3]))) {
            Arrays.stream(part[1].split(",")).forEach(scenario::apply);
            return part[0] + "|" + part[1] + "|" + scenario.values();
        }
    }

    @Override
    public void close() {
        World.removeObject(owner);
    }

    /** One step, its name and arguments joined by colons. */
    void apply(String step) {
        final String[] part = step.split(":");
        switch (part[0]) {
            case "equip" -> equip(owner.getInventory(), number(part[1]));
            case "petEquip" -> equip(creature.getInventory(), number(part[1]));
            case "unequip" -> owner.getInventory().unEquipItemInSlot(number(part[1]));
            case "enchant" ->
                owner.getInventory().getPaperdollItem(number(part[1])).setEnchantLevel(number(part[2]));
            case "skill" -> give(owner, number(part[1]), number(part[2]));
            case "creatureSkill" -> give(creature, number(part[1]), number(part[2]));
            case "henna" -> {
                if (Hennas.getInstance().drawnOn(owner).size() < DrawnHennas.SLOTS) {
                    Hennas.getInstance().draw(owner, HennaData.getInstance().getHenna(number(part[1])));
                }
            }
            case "olympiad" -> {
                if (OlympiadMatches.isInArena(owner)) {
                    OlympiadMatches.leave(owner);
                } else {
                    OlympiadMatches.enterArena(owner, 1, 1, 0);
                }
            }
            case "transform" -> TransformData.getInstance().transformPlayer(number(part[1]), owner);
            case "untransform" -> Transformations.end(owner);
            case "hp" -> Health.setHp(owner, Math.max(1, owner.getMaxHp() * Double.parseDouble(part[1])));
            case "creatureHp" -> Health.setHp(creature, Math.max(1, creature.getMaxHp() * Double.parseDouble(part[1])));
            case "turn" -> target.setHeading(number(part[1]));
            case "share" -> {
                final Map<Stat, Double> share = new EnumMap<>(Stat.class);
                for (String one : part[1].split("/")) {
                    final String[] pair = one.split("=");
                    share.put(Stat.valueOf(pair[0]), Double.valueOf(pair[1]));
                }
                ServitorShares.begin(owner, share);
            }
            default -> throw new IllegalArgumentException(step);
        }
    }

    String values() {
        return GETTERS.entrySet().stream()
                .map(getter -> getter.getKey() + "=" + getter.getValue().applyAsDouble(creature, target))
                .collect(Collectors.joining(" "));
    }

    /** The numbers of a player that stands alone, by name. */
    static Map<String, Double> numbers(Player player) {
        final Map<String, Double> numbers = new TreeMap<>();
        GETTERS.forEach((name, getter) -> numbers.put(name, getter.applyAsDouble(player, player)));
        return numbers;
    }

    private static int number(String text) {
        return Integer.parseInt(text);
    }

    private Item add(Inventory inventory, int itemId) {
        return inventory.addItem(ItemProcessType.NONE, itemId, 1, owner, null);
    }

    private void equip(Inventory inventory, int itemId) {
        final Item item = add(inventory, itemId);
        if (item != null) {
            inventory.equipItem(item);
        }
    }

    // Only the effects that give stats: the others teleport, kill or summon.
    private void give(Creature receiver, int skillId, int level) {
        final Skill skill = SkillData.getInstance().getSkill(skillId, level);
        if (skill.isPassive()) {
            Skills.add(receiver, SkillSource.LEARNED, skill);
            return;
        }

        final BuffInfo info = new BuffInfo(target, receiver, skill);
        for (EffectScope scope : EffectScope.values()) {
            final List<AbstractEffect> effects = skill.getEffects(scope);
            if (effects != null) {
                effects.stream()
                        .filter(effect ->
                                (effect != null) && !effect.getModifiers().isEmpty())
                        .forEach(info::addEffect);
            }
        }
        info.removeStats();
        info.addStats();
    }

    static Player player(PlayerClass playerClass, int level) {
        return player("Stats", playerClass, level);
    }

    static Player player(String name, PlayerClass playerClass, int level) {
        return Player.load(stored(name, playerClass, level));
    }

    /** What the player would find of itself at its next login, taken now and loaded later. */
    static Supplier<Player> saved(Player player) {
        final StoredCharacter stored = stored(player.getName(), player.getPlayerClass(), player.getLevel());
        final CharacterEntity row = player.characterRow();
        final StoredCharacter now = stored.toBuilder()
                .characterId(row.id())
                .character(row.toBuilder()
                        .effectsSavedAtGameMs(ClockBridge.gameMillis())
                        .build())
                .inventory(player.getInventory().getItems().stream()
                        .map(item -> item.toEntity(EntityIds.next(), row.id()))
                        // As the database gives them; the order decides what an armor set gives.
                        .sorted(Comparator.comparing(
                                ItemEntity::locationSlot, Comparator.nullsFirst(Comparator.naturalOrder())))
                        .toList())
                .skillSaves(Map.of(PlayerClasses.of(player).getIndex(), player.skillSaveRows()))
                .build();
        return () -> Player.load(now);
    }

    static StoredCharacter stored(String name, PlayerClass playerClass, int level) {
        final UUID id = EntityIds.next();
        return StoredCharacter.builder()
                .characterId(id)
                .character(CharacterEntity.builder()
                        .id(id)
                        .accountId(EntityIds.next())
                        .name(name)
                        .classId(playerClass.getId())
                        .baseClassId(playerClass.getId())
                        .level(level)
                        .currentHp(100)
                        .currentCp(50)
                        .currentMp(30)
                        .lastAccessAt(Instant.EPOCH)
                        .build())
                .subclasses(List.of())
                .classIndex(0)
                .otherCharacters(Map.of())
                .inventory(List.of())
                .warehouse(List.of())
                .freight(List.of())
                .skills(Map.of())
                .skillSaves(Map.of())
                .shortcuts(Map.of())
                .premiumItems(List.of())
                .petItems(List.of())
                .itemReuses(List.of())
                .friends(List.of())
                .blocked(List.of())
                .contacts(Map.of())
                .account(StoredAccount.NONE)
                .rebirthSkillIds(List.of())
                .summons(List.of())
                .summonSkillSaves(List.of())
                .offlineTradeItems(List.of())
                .offlinePlaySettings(List.of())
                .ofSlices(SavedRows.NONE)
                .worldEntry(StoredCharacter.WorldEntry.builder()
                        .transmogItemIds(List.of())
                        .build())
                .build();
    }
}
