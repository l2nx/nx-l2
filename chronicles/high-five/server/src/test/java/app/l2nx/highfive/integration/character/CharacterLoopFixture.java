/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.query.EntryQueries;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.block.Blocks;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.LobbyQueries;
import app.l2nx.highfive.character.repository.CharacterOfflinePlayPartyMemberRepository;
import app.l2nx.highfive.character.repository.CharacterParts;
import app.l2nx.highfive.character.repository.OfflinePlaySettingWriter;
import app.l2nx.highfive.character.repository.OfflineTradeItemWriter;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.FishData;
import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.data.xml.PlayerTemplateData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.integration.repository.character.StoredCharacterRepositories;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.AccountStates;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.ItemsOnGroundManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.PremiumManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.managers.RebirthManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.JdbcOnLoopProbe;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.repository.CharacterQuestRepository;
import app.l2nx.highfive.quest.repository.QuestTable;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.repository.CharacterInstanceTimeRepository;
import app.l2nx.highfive.reflection.repository.ReentryTable;
import app.l2nx.highfive.repository.account.AccountHardwareRepository;
import app.l2nx.highfive.repository.account.AccountPremiumRepository;
import app.l2nx.highfive.repository.account.AccountPrimePointsRepository;
import app.l2nx.highfive.repository.character.CharacterItemReuseRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumItemRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterRebirthRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.CharacterSkillRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlaySettingRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeItemRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.SummonSkillSaveRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsParticipantRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsStatusRepository;
import app.l2nx.highfive.repository.social.CharacterContactRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.shortcut.Macros;
import app.l2nx.highfive.shortcut.repository.CharacterMacroRepository;
import app.l2nx.highfive.shortcut.repository.MacroTable;
import app.l2nx.highfive.siege.FortSiegeManager;
import app.l2nx.highfive.taskmanagers.GameTimeTaskManager;
import app.l2nx.highfive.taskmanagers.ItemsAutoDestroyTaskManager;
import app.l2nx.highfive.territory.WarPointsOfPlayers;
import app.l2nx.highfive.territory.repository.CharacterTerritoryPointsRepository;
import app.l2nx.highfive.territory.repository.TerritoryPointsTable;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

/** Characters loaded from PostgreSQL behind the production JDBC-on-loop proxy. Managers outside the character are stubs. */
@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
@ResourceLock("GeneralConfig")
@ResourceLock("ground_items")
abstract class CharacterLoopFixture extends RepositoryTest {
    @RegisterExtension
    private static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    static final int POTION_ID = 20_000_070;
    static final int STONE_ID = 20_000_071;
    static final int ARROW_ID = 20_000_072;
    private static final byte MAX_LEVEL = 86;
    private static final List<Class<?>> OTHER_MANAGERS = List.of(
            TerritoryWarManager.class,
            Hero.class,
            CursedWeaponsManager.class,
            InstanceManager.class,
            PunishmentManager.class,
            SkillTreeData.class,
            ScriptManager.class,
            ZoneManager.class,
            OlympiadManager.class,
            HandysBlockCheckerManager.class,
            GameTimeTaskManager.class,
            FortSiegeManager.class,
            FortManager.class,
            FishData.class,
            AntiFeedManager.class,
            ItemsOnGroundManager.class,
            ItemsAutoDestroyTaskManager.class);

    final JdbcOnLoopProbe probe = new JdbcOnLoopProbe();
    private final DataSource dataSource = probe.wrap(DATA_SOURCE);
    /** Takes part in the transactions of a save; {@code JDBC} does not. */
    final JdbcClient jdbc = JdbcClient.create(dataSource);

    private final JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
    final SpringDataJdbc data = SpringDataJdbc.over(dataSource);
    private final DataSourceTransactionManager transactions = new DataSourceTransactionManager(dataSource) {
        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            if (committedUnanswered > 0) {
                committedUnanswered--;
                super.doCommit(status);
                throw new TransactionSystemException("no answer to a commit that went through");
            }
            if (unanswered == 0) {
                super.doCommit(status);
                return;
            }
            unanswered--;
            super.doRollback(status);
            throw new TransactionSystemException("no answer to the commit");
        }
    };
    // How many commits from now on the database does not take.
    int unanswered;
    // How many of the next commits go through without an answer.
    int committedUnanswered;
    final Deque<Runnable> executor = new ArrayDeque<>();
    final BackgroundQueries queries = new BackgroundQueries(executor::add, mock(TaskScheduler.class));
    final LobbyQueries lobby = new LobbyQueries(EntryQueries.on(executor::add), mock(AggregateWriter.class));
    final CharacterRepository characterRows = new CharacterRepository(jdbc, registry, data.template());
    final ItemRepository itemRows = new ItemRepository(
            jdbc,
            new NamedParameterJdbcTemplate(dataSource),
            registry,
            data.template(),
            new PetRepository(jdbc, registry));
    final SkillData skills = mock(SkillData.class);
    private final Map<Integer, EtcItem> templates = Map.of(
            Inventory.ADENA_ID,
            template(Inventory.ADENA_ID, true),
            POTION_ID,
            template(POTION_ID, true),
            STONE_ID,
            template(STONE_ID, false),
            ARROW_ID,
            template(ARROW_ID, true));
    final CharacterQuestRepository questRows = data.repository(CharacterQuestRepository.class);
    private final QuestTable quests = new QuestTable(questRows);
    final CharacterInstanceTimeRepository reentryRows = data.repository(CharacterInstanceTimeRepository.class);
    private final ReentryTable reentries = new ReentryTable(reentryRows);
    private final MacroTable macros = new MacroTable(data.repository(CharacterMacroRepository.class));
    final CharacterTerritoryPointsRepository pointRows = data.repository(CharacterTerritoryPointsRepository.class);
    private final TerritoryPointsTable points = new TerritoryPointsTable(pointRows);
    final List<MockedStatic<?>> bound = new ArrayList<>();
    private final List<Player> loggedIn = new ArrayList<>();
    private CharacterLoader loader;
    private int inventoryMaximum;
    private byte baseSubclassLevel;
    private byte maxSubclassLevel;
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");

    @BeforeEach
    void setUp() {
        final IdManager ids = new IdManager(registry);
        final WorldMail worldMail = mock(WorldMail.class);
        doAnswer(call -> {
                    call.<Consumer<Boolean>>getArgument(1).accept(true);
                    return null;
                })
                .when(worldMail)
                .onCharacterDeleted(any(), any());
        final CharInfoTable characterInfo = new CharInfoTable(characterRows);
        new ItemManager(itemRows, registry, worldMail, queries);
        final PlayerPersistenceManager persistence = new PlayerPersistenceManager(
                characterRows,
                data.repository(CharacterSkillSaveRepository.class),
                mock(Reentries.class),
                itemRows,
                worldMail,
                ids,
                new TransactionTemplate(transactions),
                queries,
                characterInfo,
                List.of());
        new Friendships(data.repository(CharacterRelationRepository.class), characterRows, queries);
        new Blocks(List.of());
        new RebirthManager();
        new PremiumManager(
                data.repository(AccountPremiumRepository.class),
                data.repository(CharacterPremiumRepository.class),
                characterRows,
                data.template(),
                queries,
                persistence);
        new SevenSigns(
                data.repository(SevenSignsParticipantRepository.class),
                data.repository(SevenSignsStatusRepository.class),
                data.template());
        new AccountStates(
                data.template(),
                data.repository(AccountPrimePointsRepository.class),
                data.repository(AccountHardwareRepository.class));
        bindStaticData();
        final PlayerLifecycles slices = new PlayerLifecycles(List.of(
                new QuestLog(quests),
                new Reentries(reentries, reentryRows),
                new Macros(macros),
                new WarPointsOfPlayers(points)));
        final MockedStatic<PlayerLifecycles> lifecycles = mockStatic(PlayerLifecycles.class, CALLS_REAL_METHODS);
        lifecycles.when(PlayerLifecycles::current).thenReturn(slices);
        bound.add(lifecycles);
        inventoryMaximum = PlayerConfig.INVENTORY_MAXIMUM_NO_DWARF;
        baseSubclassLevel = PlayerConfig.BASE_SUBCLASS_LEVEL;
        maxSubclassLevel = PlayerConfig.MAX_SUBCLASS_LEVEL;
        PlayerConfig.INVENTORY_MAXIMUM_NO_DWARF = 80;
        PlayerConfig.BASE_SUBCLASS_LEVEL = 40;
        PlayerConfig.MAX_SUBCLASS_LEVEL = 80;
        WorldLoopExtension.runInPass(World::init);
        WorldLoopExtension.installWriteBehind(
                new AggregateWriter(jdbcTemplate, transactions, executor::add, new SimpleMeterRegistry()));
        loader = new CharacterLoader(
                StoredCharacterRepositories.of(jdbc, jdbcTemplate, registry, quests, reentries, macros, points),
                parts(),
                registry,
                characterInfo,
                lobby,
                transactions);
    }

    // A failed test may leave its players in the static world, where the next test's would collide with them.
    @AfterEach
    void tearDown() {
        try {
            WorldLoopExtension.runInPass(() -> loggedIn.stream()
                    .filter(player -> World.getPlayer(player.getObjectId()) == player)
                    .forEach(World::removeObject));
        } finally {
            bound.forEach(MockedStatic::close);
            PlayerConfig.INVENTORY_MAXIMUM_NO_DWARF = inventoryMaximum;
            PlayerConfig.BASE_SUBCLASS_LEVEL = baseSubclassLevel;
            PlayerConfig.MAX_SUBCLASS_LEVEL = maxSubclassLevel;
            maxAdena.close();
        }
    }

    UUID storedCharacter() {
        final UUID characterId = insertCharacter();
        insertItem(characterId, Inventory.ADENA_ID, 1_000);
        insertItem(characterId, POTION_ID, 5);
        insertItem(characterId, STONE_ID, 1);
        insertItem(characterId, ARROW_ID, 10);
        JDBC.sql("INSERT INTO character_subclasses (character_id, class_index, class_id) VALUES (?, 1, ?)")
                .param(characterId)
                .param(PlayerClass.KNIGHT.getId())
                .update();
        return characterId;
    }

    Player login(UUID characterId) {
        final List<Player> entered = new ArrayList<>();
        final GameClient client = client(characterId);
        WorldLoopExtension.runInPass(() -> startLogin(characterId, client, entered));
        WorldLoopExtension.settle(executor);
        assertThat(entered).as("player of %s", characterId).hasSize(1);
        return entered.getFirst();
    }

    /** On the loop; the player joins {@code entered} once the rows are read. */
    void startLogin(UUID characterId, GameClient client, List<Player> entered) {
        loader.load(characterId, client, player -> {
            World.addObject(player);
            loggedIn.add(player);
            entered.add(player);
        });
    }

    void logout(Player player) {
        WorldLoopExtension.runInPass(() -> Disconnection.of(player).storeAndDelete());
        WorldLoopExtension.settle(executor);
    }

    GameClient client(UUID characterId) {
        final GameClient client = mock(GameClient.class);
        when(client.session()).thenReturn(mock(Session.class));
        when(client.port()).thenReturn(mock(ClientPort.class));
        when(client.getConnectionState()).thenReturn(SessionState.AUTHED);
        when(client.getAccountId())
                .thenReturn(JDBC.sql("SELECT account_id FROM characters WHERE id = ?")
                        .param(characterId)
                        .query(UUID.class)
                        .single());
        return client;
    }

    private void bindStaticData() {
        final PlayerTemplate template = mock(PlayerTemplate.class);
        when(template.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        when(template.getRace()).thenReturn(Race.HUMAN);
        final PlayerTemplateData playerTemplates = mock(PlayerTemplateData.class);
        when(playerTemplates.getTemplate(anyInt())).thenReturn(template);
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(anyInt())).thenAnswer(call -> templates.get(call.<Integer>getArgument(0)));
        final ExperienceData experience = mock(ExperienceData.class);
        when(experience.getMaxLevel()).thenReturn(MAX_LEVEL);
        when(experience.getExpForLevel(anyInt())).thenAnswer(call -> 1_000L * call.<Integer>getArgument(0));
        final Map<Class<?>, Object> singletons = new HashMap<>();
        singletons.put(ExperienceData.class, experience);
        singletons.put(PlayerTemplateData.class, playerTemplates);
        singletons.put(ItemData.class, items);
        singletons.put(SkillData.class, skills);
        singletons.put(HennaData.class, mock(HennaData.class));
        singletons.put(EnchantItemOptionsData.class, mock(EnchantItemOptionsData.class));
        singletons.put(OptionData.class, mock(OptionData.class));
        OTHER_MANAGERS.forEach(type -> singletons.put(type, mock(type)));
        singletons.forEach((type, instance) -> bound.add(bind(type, instance)));
        final MockedStatic<Geo> geo = mockStatic(Geo.class);
        bound.add(geo);
        geo.when(() -> Geo.reachable(any(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new Location(call.getArgument(1), call.getArgument(2), call.getArgument(3)));
        geo.when(() -> Geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new Location(call.getArgument(3), call.getArgument(4), call.getArgument(5)));
    }

    // Static mocks are thread-local; the passes run on the test thread.
    static <T> MockedStatic<T> bind(Class<T> type, Object instance) {
        final MockedStatic<T> mocked = mockStatic(type);
        mocked.when(() -> type.getMethod("getInstance").invoke(null)).thenReturn(instance);
        return mocked;
    }

    private CharacterParts parts() {
        return new CharacterParts(
                data.template(),
                characterRows,
                data.repository(CharacterSubclassRepository.class),
                data.repository(CharacterSkillRepository.class),
                data.repository(CharacterSkillSaveRepository.class),
                List.of(quests, reentries, macros, points),
                data.repository(CharacterContactRepository.class),
                data.repository(CharacterRelationRepository.class),
                data.repository(CharacterPremiumItemRepository.class),
                data.repository(CharacterPremiumRepository.class),
                data.repository(CharacterRebirthRepository.class),
                data.repository(CharacterTransmogRepository.class),
                data.repository(CharacterSummonRepository.class),
                data.repository(SummonSkillSaveRepository.class),
                data.repository(CharacterOfflinePlayPartyMemberRepository.class),
                data.repository(CharacterOfflinePlaySettingRepository.class),
                new OfflinePlaySettingWriter(data.template(), jdbc),
                data.repository(CharacterShortcutRepository.class),
                data.repository(CharacterItemReuseRepository.class),
                data.repository(OfflineTradeRepository.class),
                data.repository(OfflineTradeItemRepository.class),
                new OfflineTradeItemWriter(data.template(), jdbc),
                itemRows,
                registry);
    }

    static EtcItem template(int itemTemplateId, boolean stackable) {
        return new EtcItem(new StatSet(
                Map.of("item_id", itemTemplateId, "name", "Item " + itemTemplateId, "is_stackable", stackable)));
    }
}
