/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.RowChanges;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.character.repository.CharacterOfflinePlayPartyMemberRepository;
import app.l2nx.highfive.character.repository.CharacterParts;
import app.l2nx.highfive.character.repository.OfflinePlaySettingWriter;
import app.l2nx.highfive.character.repository.OfflineTradeItemWriter;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.PlayerTemplateData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.AccountStates;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.PremiumManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillOperateType;
import app.l2nx.highfive.network.StateViews;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.QuestPlay;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.repository.CharacterQuestRepository;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import app.l2nx.highfive.quest.repository.QuestTable;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.repository.CharacterInstanceTimeRepository;
import app.l2nx.highfive.reflection.repository.ReentryTable;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ReplicationMetrics;
import app.l2nx.highfive.replication.system.ReplicationProperties;
import app.l2nx.highfive.replication.system.StateReplication;
import app.l2nx.highfive.repository.account.AccountHardwareRepository;
import app.l2nx.highfive.repository.account.AccountPrimePointsRepository;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import app.l2nx.highfive.repository.character.CharacterItemReuseRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumItemRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.CharacterSkillRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlaySettingRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeItemRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.SummonSkillSaveRepository;
import app.l2nx.highfive.repository.social.CharacterContactRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.shortcut.Macros;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.repository.CharacterMacro;
import app.l2nx.highfive.shortcut.repository.CharacterMacroRepository;
import app.l2nx.highfive.shortcut.repository.MacroTable;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.stream.Stream;
import org.mockito.MockMakers;
import org.mockito.MockSettings;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * A character in the world with many rows, for the saves on the world loop. The static-data and store mocks of the load are
 * unbound before measuring; run from the datapack directory, as the engine reads {@code ./data}.
 */
final class CharacterFixture implements AutoCloseable {
    private static final int CLASSES = 4;
    private static final int QUESTS = 25;
    private static final int MACROS = 48;
    private static final int MACRO_COMMANDS = 12;
    private static final int SHORTCUT_PAGES = 11;
    private static final int SHORTCUT_SLOTS = 12;
    private static final int SAVES_PER_OTHER_CLASS = 3;
    private static final int RUNNING_EFFECTS = 5;
    private static final CharacterQuestRepository QUESTS_STORED = mock(CharacterQuestRepository.class);
    private static final QuestTable QUEST_ROWS = new QuestTable(QUESTS_STORED);
    private static final CharacterInstanceTimeRepository INSTANCE_TIMES = mock(CharacterInstanceTimeRepository.class);
    private static final ReentryTable REENTRY_ROWS = new ReentryTable(INSTANCE_TIMES);
    private static final CharacterMacroRepository MACROS_STORED = mock(CharacterMacroRepository.class);
    private static final MacroTable MACRO_ROWS = new MacroTable(MACROS_STORED);
    private static final int SKILL_REUSES = 5;
    private static final int ITEM_REUSES = 5;
    private static final int MAX_BUFFS = 24;
    private static final int FIRST_ITEM_TEMPLATE = 30_000;
    private static final int FIRST_SKILL_ID = 1_000;
    private static final int FIRST_BUFF_ID = 5_000;
    private static final int FIRST_REUSE_SKILL_ID = 6_000;
    private static final int[] CLASS_IDS = {
        PlayerClass.GLADIATOR.getId(),
        PlayerClass.PALADIN.getId(),
        PlayerClass.TREASURE_HUNTER.getId(),
        PlayerClass.WIZARD.getId()
    };
    private static final List<Class<?>> STORES = List.of(
            PlayerPersistenceManager.class,
            ItemManager.class,
            Friendships.class,
            PremiumManager.class,
            SevenSigns.class);
    private static final List<Class<?>> STATIC_DATA = List.of(
            CharInfoTable.class,
            Hero.class,
            CursedWeaponsManager.class,
            SkillTreeData.class,
            TerritoryWarManager.class,
            SevenSignsFestival.class);

    private final int skillsPerClass;
    private final int inventoryItems;
    private final int warehouseItems;

    private Loop previous;
    private StateReplication previousReplication;
    private MassWork previousWork;
    private FixedClockBinding clockBinding;
    private ManualGameClock clock;
    private Loop loop;
    private IdentityRegistry registry;
    private final Map<UUID, ItemEntity> storedItems = new HashMap<>();
    private StoredCharacter stored;
    private Player player;
    private final List<Player> crowd = new ArrayList<>();

    CharacterFixture(int skillsPerClass, int inventoryItems, int warehouseItems) {
        this.skillsPerClass = skillsPerClass;
        this.inventoryItems = inventoryItems;
        this.warehouseItems = warehouseItems;
    }

    /** On the benchmark thread, which therefore owns the world loop and the thread-local static mocks. */
    void open() {
        open(0);
    }

    /** @param others characters beside the one of the fixture, as loaded and with no quests */
    void open(int others) {
        clock = new ManualGameClock(Instant.parse("2026-10-26T12:00:00Z"), ZoneOffset.UTC);
        loop = new Loop(PartitionRuntime.WORLD, clock, 1L, EngineProperties.defaults(), new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = WorldPartition.swap(loop);
        previousWork = MassWork.swap(new MassWork(System::nanoTime));
        previousReplication = Replication.swap(new StateReplication(
                ReplicationProperties.builder()
                        .interval(Duration.ofMillis(50))
                        .movementInterval(Duration.ofMillis(100))
                        .appearanceInterval(Duration.ofMillis(100))
                        .passBudget(Duration.ofMillis(10))
                        .build(),
                new ReplicationMetrics(new SimpleMeterRegistry()),
                System::nanoTime,
                new StateViews()));
        final SplittableRandom random = new SplittableRandom(42L);
        clockBinding = FixedClockBinding.bind(clock, () -> random);
        // The load attaches the account variables to the write-behind; nothing here saves through it.
        WorldPartition.install(new WriteBehind(
                new AggregateWriter(
                        mock(JdbcTemplate.class),
                        mock(PlatformTransactionManager.class),
                        Runnable::run,
                        new SimpleMeterRegistry()),
                WorldPartition.inFlightAggregates(),
                loop,
                Duration.ofSeconds(30),
                Duration.ofDays(1),
                new SimpleMeterRegistry()));

        registry = new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
        new IdManager(registry);
        // Not a mock of the load: a save asks it too, where the character is while it is in an instance.
        new InstanceManager(null);
        final UUID characterId = EntityIds.next();
        when(QUESTS_STORED.findAllByCharacterIds(List.of(characterId))).thenReturn(quests(characterId));
        stored = stored(characterId);
        // Built before the skill data is mocked: a skill's reuse key comes from a static method of it.
        final Map<Integer, Skill> learned = new HashMap<>();
        stored.skills()
                .get(0)
                .forEach(row -> learned.put(
                        row.id().skillId(), skill(row.id().skillId(), row.skillLevel(), SkillOperateType.P)));
        final AbnormalType[] types = AbnormalType.values();
        final List<Skill> buffs = new ArrayList<>(RUNNING_EFFECTS);
        for (int i = 0; i < RUNNING_EFFECTS; i++) {
            buffs.add(buff(FIRST_BUFF_ID + i, types[i + 1]));
        }
        final List<Skill> reused = new ArrayList<>(SKILL_REUSES);
        for (int i = 0; i < SKILL_REUSES; i++) {
            reused.add(skill(FIRST_REUSE_SKILL_ID + i, 1, SkillOperateType.A1));
        }

        new PlayerLifecycles(List.of(
                        new QuestLog(QUEST_ROWS), new Reentries(REENTRY_ROWS, INSTANCE_TIMES), new Macros(MACRO_ROWS)))
                .install(loop);
        final List<MockedStatic<?>> bound = bindSingletons(learned);
        try {
            player = Player.load(stored);
            enterWorld(player, buffs, reused);
            for (int i = 0; i < others; i++) {
                final Player other = Player.load(stored(EntityIds.next()));
                other.restoreEffects();
                other.getStat()
                        .addMaxBuffCount(MAX_BUFFS - GameSettings.EFFECTS.get().buffs());
                crowd.add(other);
            }
        } finally {
            bound.forEach(MockedStatic::close);
        }
    }

    Loop loop() {
        return loop;
    }

    Player player() {
        return player;
    }

    List<Player> crowd() {
        return crowd;
    }

    ManualGameClock clock() {
        return clock;
    }

    /**
     * The parts of the character with saved-rows of their own. The first save writes what the load left out of the stored
     * rows; from then on memory equals them.
     */
    List<AggregatePart<?, ?>> savedParts() {
        final List<AggregatePart<?, ?>> parts =
                parts().aggregate(stored, player).parts();
        parts.forEach(this::commit);
        return parts;
    }

    /** Changes ten rows. */
    void change() {
        change(player);
    }

    @Override
    public void close() {
        clockBinding.close();
        WorldPartition.swap(previous);
        Replication.swap(previousReplication);
        MassWork.swap(previousWork);
    }

    private <K, R> void commit(AggregatePart<K, R> part) {
        final RowChanges<K, R> changes = part.changes();
        Stream.concat(changes.inserts().values().stream(), changes.updates().values().stream())
                .forEach(this::keep);
        part.committed(changes);
    }

    private List<ItemEntity> kept(List<ItemEntity> items) {
        items.forEach(this::keep);
        return items;
    }

    private void keep(Object row) {
        if (row instanceof ItemEntity item) {
            storedItems.put(item.id(), item);
        }
    }

    private static void enterWorld(Player player, List<Skill> buffs, List<Skill> reused) {
        player.restoreEffects();
        player.getStat().addMaxBuffCount(MAX_BUFFS - GameSettings.EFFECTS.get().buffs());
        buffs.forEach(buff -> player.getEffectList().add(new BuffInfo(player, player, buff)));
        reused.forEach(skill -> Cooldowns.start(player, skill, 600_000));
        final List<Item> held = player.getInventory().getItems().stream().toList();
        for (int i = 0; i < ITEM_REUSES; i++) {
            Cooldowns.start(player, held.get(i), 600_000);
        }

        final Quests quests = new Quests();
        for (int i = 0; i < QUESTS; i++) {
            quests.defineAbandonable(questName(i), i + 1);
        }
        QuestLog.open(player);
        final int saves = (CLASSES - 1) * SAVES_PER_OTHER_CLASS + RUNNING_EFFECTS + SKILL_REUSES;
        if ((player.skillSaveRows().size() != saves)
                || (QuestTable.rowsOf(player).size() != QUESTS * 4)
                || (player.itemReuseRows().size() != ITEM_REUSES)) {
            throw new IllegalStateException("The fixture misses skill saves, quest rows or item reuses");
        }
    }

    // Item counts, a quest step and a kill: the kind of rows a save window of play changes.
    private static void change(Player player) {
        final List<Item> held = player.getInventory().getItems().stream().toList();
        for (int i = 0; i < 6; i++) {
            held.get(i).setCount(held.get(i).getCount() + 1);
        }
        final QuestProgress progress = Quests.current().byName(player, questName(0));
        progress.advanceQuietlyTo(2);
        progress.set(QuestCounter.named("kills"), 1);
        QuestPlay.write(player, questName(0), "memo", "step-1");
        Kills.setWon(player, Kills.won(player) + 1);
    }

    private StoredCharacter stored(UUID characterId) {
        final CharacterEntity character = CharacterEntity.builder()
                .id(characterId)
                .accountId(EntityIds.next())
                .name("Heavy")
                .classId(CLASS_IDS[0])
                .baseClassId(CLASS_IDS[0])
                .level(85)
                .currentHp(100)
                .currentCp(50)
                .currentMp(30)
                .build();
        final List<CharacterSubclass> subclasses = new ArrayList<>();
        final Map<Integer, List<CharacterSkill>> skills = new LinkedHashMap<>();
        final Map<Integer, List<CharacterSkillSave>> saves = new LinkedHashMap<>();
        for (int classIndex = 0; classIndex < CLASSES; classIndex++) {
            if (classIndex > 0) {
                subclasses.add(CharacterSubclass.builder()
                        .id(new CharacterSubclass.Key(characterId, classIndex))
                        .classId(CLASS_IDS[classIndex])
                        .level(80)
                        .build());
                saves.put(classIndex, savesOf(characterId, classIndex));
            }
            skills.put(classIndex, skillsOf(characterId, classIndex));
        }
        final List<ItemEntity> inventory = items(0, inventoryItems, ItemLocation.INVENTORY);
        final List<ItemEntity> warehouse = items(inventoryItems, warehouseItems, ItemLocation.WAREHOUSE);
        final Map<Integer, List<CharacterShortcut>> shortcuts = new HashMap<>();
        for (int classIndex = 0; classIndex < CLASSES; classIndex++) {
            shortcuts.put(classIndex, shortcutsOf(characterId, classIndex, inventory));
        }
        when(MACROS_STORED.findAllByCharacterIds(List.of(characterId))).thenReturn(macros(characterId));
        return StoredCharacter.builder()
                .characterId(characterId)
                .character(character)
                .subclasses(subclasses)
                .classIndex(0)
                .otherCharacters(Map.of())
                .inventory(inventory)
                .warehouse(warehouse)
                .freight(List.of())
                .skills(skills)
                .skillSaves(saves)
                .shortcuts(shortcuts)
                .ofSlices(SavedRows.read(List.of(MACRO_ROWS, QUEST_ROWS), characterId))
                .premiumItems(List.of())
                .petItems(List.of())
                .itemReuses(List.of())
                .friends(List.of())
                .blocked(List.of())
                .contacts(Map.of())
                .account(StoredAccount.NONE)
                .summons(List.of())
                .summonSkillSaves(List.of())
                .offlineTradeItems(List.of())
                .offlinePlaySettings(List.of())
                .worldEntry(StoredCharacter.WorldEntry.builder()
                        .transmogItemIds(List.of())
                        .build())
                .build();
    }

    private List<CharacterSkill> skillsOf(UUID characterId, int classIndex) {
        final List<CharacterSkill> rows = new ArrayList<>(skillsPerClass);
        for (int i = 0; i < skillsPerClass; i++) {
            rows.add(CharacterSkill.builder()
                    .id(CharacterSkill.Key.builder()
                            .characterId(characterId)
                            .classIndex(classIndex)
                            .skillId(FIRST_SKILL_ID + i)
                            .build())
                    .skillLevel(i % 10 + 1)
                    .build());
        }
        return rows;
    }

    // The effects a class not in play left with, frozen at the save that stored them.
    private static List<CharacterSkillSave> savesOf(UUID characterId, int classIndex) {
        final List<CharacterSkillSave> rows = new ArrayList<>(SAVES_PER_OTHER_CLASS);
        for (int i = 0; i < SAVES_PER_OTHER_CLASS; i++) {
            rows.add(CharacterSkillSave.builder()
                    .id(CharacterSkillSave.Key.builder()
                            .characterId(characterId)
                            .classIndex(classIndex)
                            .skillId(FIRST_BUFF_ID + i)
                            .skillLevel(1)
                            .build())
                    .restoreType(SkillRestoreType.EFFECT)
                    .endsAtGameMs(9_000_600_000L)
                    .tickOriginGameMs(9_000_000_000L)
                    .frozenAtGameMs(9_000_300_000L)
                    .buffOrder(i + 1)
                    .build());
        }
        return rows;
    }

    private static List<ItemEntity> items(int first, int count, ItemLocation location) {
        final List<ItemEntity> rows = new ArrayList<>(count);
        for (int i = first; i < first + count; i++) {
            rows.add(ItemEntity.builder()
                    .id(EntityIds.next())
                    .itemTemplateId(FIRST_ITEM_TEMPLATE + i)
                    .count(1)
                    .location(location)
                    .enchantLevel(i % 16)
                    .version(1)
                    .build());
        }
        return rows;
    }

    private static String questName(int number) {
        return "Q%05d_Bench".formatted(number);
    }

    private static List<CharacterQuestVariable> quests(UUID characterId) {
        final List<CharacterQuestVariable> rows = new ArrayList<>(QUESTS * 4);
        for (int i = 0; i < QUESTS; i++) {
            final String quest = questName(i);
            rows.add(questRow(characterId, quest, "<state>", "Started"));
            rows.add(questRow(characterId, quest, "cond", Integer.toString(i % 7 + 1)));
            rows.add(questRow(characterId, quest, "memo", "step-" + i));
            rows.add(questRow(characterId, quest, "kills", Integer.toString(i * 3)));
        }
        return rows;
    }

    private static CharacterQuestVariable questRow(UUID characterId, String quest, String name, String content) {
        return CharacterQuestVariable.builder()
                .id(CharacterQuestVariable.Key.builder()
                        .characterId(characterId)
                        .questName(quest)
                        .name(name)
                        .build())
                .content(content)
                .build();
    }

    private static List<CharacterMacro> macros(UUID characterId) {
        final StringBuilder commands = new StringBuilder();
        for (int c = 0; c < MACRO_COMMANDS; c++) {
            commands.append(c % 2 == 0 ? "1," + (FIRST_SKILL_ID + c) + ",1;" : "3,0,0,/target Bench" + c + ";");
        }
        final List<CharacterMacro> rows = new ArrayList<>(MACROS);
        for (int i = 0; i < MACROS; i++) {
            rows.add(CharacterMacro.builder()
                    .id(new CharacterMacro.Key(characterId, 1_000 + i))
                    .icon(i % 8)
                    .name("Macro " + i)
                    .description("Bench macro " + i)
                    .acronym("M" + i)
                    .commands(commands.toString())
                    .build());
        }
        return rows;
    }

    private static List<CharacterShortcut> shortcutsOf(UUID characterId, int classIndex, List<ItemEntity> inventory) {
        final List<CharacterShortcut> rows = new ArrayList<>(SHORTCUT_PAGES * SHORTCUT_SLOTS);
        for (int page = 0; page < SHORTCUT_PAGES; page++) {
            for (int slot = 0; slot < SHORTCUT_SLOTS; slot++) {
                final int n = page * SHORTCUT_SLOTS + slot;
                final CharacterShortcut.CharacterShortcutBuilder row = CharacterShortcut.builder()
                        .id(CharacterShortcut.Key.builder()
                                .characterId(characterId)
                                .classIndex(classIndex)
                                .page(page)
                                .slot(slot)
                                .build());
                rows.add(
                        switch (n % 4) {
                            case 0 ->
                                row.shortcutType(ShortcutType.ITEM)
                                        .itemId(inventory.get(n).id())
                                        .build();
                            case 1 ->
                                row.shortcutType(ShortcutType.SKILL)
                                        .targetId(FIRST_SKILL_ID + n)
                                        .skillLevel(n % 10 + 1)
                                        .build();
                            case 2 ->
                                row.shortcutType(ShortcutType.ACTION)
                                        .targetId(n)
                                        .build();
                            default ->
                                row.shortcutType(ShortcutType.MACRO)
                                        .targetId(1_000 + n % MACROS)
                                        .build();
                        });
            }
        }
        return rows;
    }

    /** A database that takes every row and keeps the items; of the small tables it has no row. */
    private CharacterParts parts() {
        final JdbcAggregateOperations template =
                mock(JdbcAggregateOperations.class, withSettings().stubOnly());
        when(template.insertAll(any())).thenAnswer(call -> call.getArgument(0));
        final DataAccessStrategy updates =
                mock(DataAccessStrategy.class, withSettings().stubOnly());
        when(template.getDataAccessStrategy()).thenReturn(updates);
        when(updates.update(any(), any())).thenReturn(true);
        Stream.of(stored.inventory(), stored.warehouse(), stored.freight(), stored.petItems())
                .flatMap(List::stream)
                .forEach(this::keep);
        final ItemRepository items = mock(ItemRepository.class, withSettings().stubOnly());
        when(items.insert(anyList())).thenAnswer(call -> kept(call.getArgument(0)));
        when(items.update(anyList(), anyList())).thenAnswer(call -> kept(call.getArgument(0)));
        when(items.findHeld(anySet(), anySet())).thenAnswer(_ -> List.copyOf(storedItems.values()));
        return new CharacterParts(
                template,
                mock(CharacterRepository.class),
                mock(CharacterSubclassRepository.class),
                mock(CharacterSkillRepository.class),
                mock(CharacterSkillSaveRepository.class),
                List.of(QUEST_ROWS, REENTRY_ROWS, MACRO_ROWS),
                mock(CharacterContactRepository.class),
                mock(CharacterRelationRepository.class),
                mock(CharacterPremiumItemRepository.class),
                mock(CharacterPremiumRepository.class),
                mock(CharacterTransmogRepository.class),
                mock(CharacterSummonRepository.class),
                mock(SummonSkillSaveRepository.class),
                mock(CharacterOfflinePlayPartyMemberRepository.class),
                mock(CharacterOfflinePlaySettingRepository.class),
                mock(OfflinePlaySettingWriter.class),
                mock(CharacterShortcutRepository.class),
                mock(CharacterItemReuseRepository.class),
                mock(OfflineTradeRepository.class),
                mock(OfflineTradeItemRepository.class),
                mock(OfflineTradeItemWriter.class),
                items,
                registry);
    }

    // The load reads templates and stores through their singletons; static mocks are thread-local. Only these take the
    // inline mock maker: the jmh source set defaults to subclass mocks, which leave every other class uninstrumented.
    private static List<MockedStatic<?>> bindSingletons(Map<Integer, Skill> learned) {
        final Map<Class<?>, Object> singletons = new LinkedHashMap<>();
        final ExperienceData experience = mock(ExperienceData.class, inline());
        when(experience.getMaxLevel()).thenReturn((byte) 86);
        singletons.put(ExperienceData.class, experience);
        STATIC_DATA.forEach(type -> singletons.put(type, mock(type, inline())));
        STORES.forEach(type -> singletons.put(type, mock(type, inline())));
        singletons.put(
                AccountStates.class,
                new AccountStates(
                        mock(JdbcAggregateOperations.class),
                        mock(AccountPrimePointsRepository.class),
                        mock(AccountHardwareRepository.class)));
        final List<MockedStatic<?>> bound = new ArrayList<>();
        bound.add(mockStatic(Geo.class, inline()));
        singletons.forEach((type, instance) -> bound.add(bind(type, instance)));

        final Map<Integer, PlayerTemplate> templates = new HashMap<>();
        final PlayerTemplateData templateData = mock(PlayerTemplateData.class, inline());
        when(templateData.getTemplate(anyInt()))
                .thenAnswer(call -> templates.computeIfAbsent(call.getArgument(0), CharacterFixture::template));
        final Map<Integer, EtcItem> items = new HashMap<>();
        final ItemData itemData = mock(ItemData.class, inline());
        // Only the fixture's items: the fists the load looks up stay unknown, as without a weapon template.
        when(itemData.getTemplate(anyInt()))
                .thenAnswer(call -> call.<Integer>getArgument(0) < FIRST_ITEM_TEMPLATE
                        ? null
                        : items.computeIfAbsent(
                                call.getArgument(0),
                                id -> new EtcItem(new StatSet(Map.of("item_id", id, "name", "Bench " + id)))));
        final SkillData skillData = mock(SkillData.class, inline());
        when(skillData.getSkill(anyInt(), anyInt())).thenAnswer(call -> learned.get(call.<Integer>getArgument(0)));
        bound.add(bind(PlayerTemplateData.class, templateData));
        bound.add(bind(ItemData.class, itemData));
        bound.add(bind(SkillData.class, skillData));
        bound.add(bind(HennaData.class, mock(HennaData.class, inline())));
        return bound;
    }

    private static MockSettings inline() {
        return withSettings().mockMaker(MockMakers.INLINE);
    }

    private static <T> MockedStatic<T> bind(Class<T> type, Object instance) {
        final MockedStatic<T> mocked = mockStatic(type, inline());
        mocked.when(() -> type.getMethod("getInstance").invoke(null)).thenReturn(instance);
        return mocked;
    }

    private static PlayerTemplate template(int classId) {
        return new PlayerTemplate(
                new StatSet(Map.of(
                        "classId",
                        classId,
                        "baseHpMax",
                        3_000,
                        "baseCpMax",
                        2_000,
                        "baseMpMax",
                        1_500,
                        "collisionFemaleradius",
                        8,
                        "collisionFemaleheight",
                        23)),
                List.of());
    }

    private static Skill skill(int id, int level, SkillOperateType type) {
        return new Skill(new StatSet(Map.of("skill_id", id, "level", level, "operateType", type)));
    }

    private static Skill buff(int id, AbnormalType type) {
        return new Skill(new StatSet(Map.of(
                "skill_id",
                id,
                "level",
                1,
                "operateType",
                SkillOperateType.A2,
                "abnormalType",
                type,
                "abnormalLevel",
                1,
                "abnormalTime",
                1_200)));
    }
}
