/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.mail.ItemCount;
import app.l2nx.engine.mail.MailItems;
import app.l2nx.engine.mail.Reservation;
import app.l2nx.engine.mail.ReserveResult;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.CharacterSummaries;
import app.l2nx.highfive.character.repository.CharacterParts;
import app.l2nx.highfive.character.repository.CharacterSlots;
import app.l2nx.highfive.character.repository.OfflinePlaySettingWriter;
import app.l2nx.highfive.character.repository.OfflineTradeItemWriter;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.FishData;
import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.PlayerTemplateData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoomList;
import app.l2nx.highfive.entity.groups.matching.PartyMatchWaitingList;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.integration.repository.character.StoredCharacterRepositories;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.repository.CommittedItem;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.mail.WorldMailItemsAccess;
import app.l2nx.highfive.managers.AccountVariablesManager;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.CharacterRelationsManager;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.ItemsOnGroundManager;
import app.l2nx.highfive.managers.MercTicketManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.PremiumManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.managers.RebirthManager;
import app.l2nx.highfive.managers.RecipeManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendListExtended;
import app.l2nx.highfive.partition.JdbcOnLoopProbe;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.repository.CharacterQuestRepository;
import app.l2nx.highfive.quest.repository.QuestTable;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.repository.CharacterInstanceTimeRepository;
import app.l2nx.highfive.reflection.repository.ReentryTable;
import app.l2nx.highfive.repository.account.AccountPremiumRepository;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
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
import app.l2nx.highfive.repository.character.CharacterVariableRepository;
import app.l2nx.highfive.repository.character.model.CharacterSummaryRow;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlayPartyMemberRepository;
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
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.Macros;
import app.l2nx.highfive.shortcut.Shortcut;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.shortcut.repository.CharacterMacroRepository;
import app.l2nx.highfive.shortcut.repository.MacroTable;
import app.l2nx.highfive.taskmanagers.GameTimeTaskManager;
import app.l2nx.highfive.taskmanagers.ItemsAutoDestroyTaskManager;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A PostgreSQL-loaded character played from login to logout behind the production JDBC-on-loop proxy: no path runs a
 * statement on the world loop. Managers outside the character (zones, sieges, olympiad) are stubs.
 */
@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
@ResourceLock("GeneralConfig")
@ResourceLock("ground_items")
class CharacterLoopJdbcTest extends RepositoryTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int POTION_ID = 20_000_070;
    private static final int STONE_ID = 20_000_071;
    private static final int ARROW_ID = 20_000_072;
    private static final String QUEST = "Q00999_Progress";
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
            RecipeManager.class,
            PartyMatchWaitingList.class,
            PartyMatchRoomList.class,
            HandysBlockCheckerManager.class,
            GameTimeTaskManager.class,
            FortSiegeManager.class,
            FortManager.class,
            FishData.class,
            AntiFeedManager.class,
            ItemsOnGroundManager.class,
            ItemsAutoDestroyTaskManager.class);

    private final JdbcOnLoopProbe probe = new JdbcOnLoopProbe();
    private final DataSource dataSource = probe.wrap(DATA_SOURCE);
    private final JdbcClient jdbc = JdbcClient.create(dataSource);
    private final JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
    private final SpringDataJdbc data = SpringDataJdbc.over(dataSource);
    private final DataSourceTransactionManager transactions = new DataSourceTransactionManager(dataSource) {
        @Override
        protected void doCommit(DefaultTransactionStatus status) {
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
    private int unanswered;
    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final BackgroundQueries queries = new BackgroundQueries(executor::add, mock(TaskScheduler.class));
    private final CharacterRepository characterRows = new CharacterRepository(jdbc, registry, data.template());
    private final ItemRepository itemRows =
            new ItemRepository(jdbc, registry, data.template(), new PetRepository(jdbc, registry));
    private final MailItems mailItems = WorldMailItemsAccess.create(registry);
    private final SkillData skills = mock(SkillData.class);
    private final Map<Integer, EtcItem> templates = Map.of(
            Inventory.ADENA_ID,
            template(Inventory.ADENA_ID, true),
            POTION_ID,
            template(POTION_ID, true),
            STONE_ID,
            template(STONE_ID, false),
            ARROW_ID,
            template(ARROW_ID, true));
    private final CharacterQuestRepository questRows = data.repository(CharacterQuestRepository.class);
    private final QuestTable quests = new QuestTable(questRows);
    private final CharacterInstanceTimeRepository reentryRows = data.repository(CharacterInstanceTimeRepository.class);
    private final ReentryTable reentries = new ReentryTable(reentryRows);
    private final MacroTable macros = new MacroTable(data.repository(CharacterMacroRepository.class));
    private final List<MockedStatic<?>> bound = new ArrayList<>();
    private final List<Player> loggedIn = new ArrayList<>();
    private CharacterLoader loader;
    private int inventoryMaximum;
    private byte baseSubclassLevel;
    private byte maxSubclassLevel;
    private long maxAdena;

    @BeforeEach
    void setUp() {
        final IdManager ids = new IdManager(registry);
        final WorldMail worldMail = mock(WorldMail.class);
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
        new CharacterRelationsManager(data.repository(CharacterRelationRepository.class), characterRows, queries);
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
        new AccountVariablesManager(data.template(), data.repository(AccountVariableRepository.class));
        bindStaticData();
        final PlayerLifecycles slices = new PlayerLifecycles(
                List.of(new QuestLog(quests), new Reentries(reentries, reentryRows), new Macros(macros)));
        final MockedStatic<PlayerLifecycles> lifecycles = mockStatic(PlayerLifecycles.class, CALLS_REAL_METHODS);
        lifecycles.when(PlayerLifecycles::current).thenReturn(slices);
        bound.add(lifecycles);
        inventoryMaximum = PlayerConfig.INVENTORY_MAXIMUM_NO_DWARF;
        baseSubclassLevel = PlayerConfig.BASE_SUBCLASS_LEVEL;
        maxSubclassLevel = PlayerConfig.MAX_SUBCLASS_LEVEL;
        PlayerConfig.INVENTORY_MAXIMUM_NO_DWARF = 80;
        PlayerConfig.BASE_SUBCLASS_LEVEL = 40;
        PlayerConfig.MAX_SUBCLASS_LEVEL = 80;
        maxAdena = PlayerConfig.MAX_ADENA;
        PlayerConfig.MAX_ADENA = 1_000_000;
        WorldLoopExtension.runInPass(World::init);
        WorldLoopExtension.installWriteBehind(
                new AggregateWriter(jdbcTemplate, transactions, executor::add, new SimpleMeterRegistry()));
        loader = new CharacterLoader(
                StoredCharacterRepositories.of(jdbc, jdbcTemplate, registry, quests, reentries, macros),
                parts(),
                registry,
                characterInfo,
                queries,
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
            PlayerConfig.MAX_ADENA = maxAdena;
        }
    }

    static Stream<Named<BiConsumer<CharacterLoopJdbcTest, Player>>> flows() {
        return Stream.of(
                Named.of("login and logout", (test, player) -> {}),
                Named.of("item use", CharacterLoopJdbcTest::useItem),
                Named.of("item drop", CharacterLoopJdbcTest::dropItem),
                Named.of("skill learn", CharacterLoopJdbcTest::learnSkill),
                Named.of("shortcut", CharacterLoopJdbcTest::registerShortcut),
                Named.of("macro", CharacterLoopJdbcTest::registerMacro),
                Named.of("quest progress", CharacterLoopJdbcTest::progressQuest),
                Named.of("class switch", CharacterLoopJdbcTest::switchClass),
                Named.of("friend add", CharacterLoopJdbcTest::addFriend),
                Named.of("friend delete (offline friend)", CharacterLoopJdbcTest::deleteOfflineFriend),
                Named.of("friend list", CharacterLoopJdbcTest::listFriends),
                Named.of("block list", CharacterLoopJdbcTest::blockAndUnblock),
                Named.of("mail send", CharacterLoopJdbcTest::sendMail),
                Named.of("mail receive", CharacterLoopJdbcTest::receiveMail));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("flows")
    void flow_shouldRunNoJdbcOnTheLoop(BiConsumer<CharacterLoopJdbcTest, Player> flow) {
        final Player player = login(storedCharacter());

        flow.accept(this, player);
        WorldLoopExtension.settle(executor);
        logout(player);

        assertThat(probe.statementsOnLoop()).as("statements on the loop").isEmpty();
        assertThat(probe.callsOnLoop()).as("JDBC calls on the loop").isZero();
    }

    /** The status is no write of its own: it is repeated with the last save, whatever the database does. */
    @Test
    void logout_shouldLeaveTheCharacterOffline_thoughTheDatabaseDidNotAnswer() {
        final Player player = login(storedCharacter());
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(player.getCharacterId(), CommitMode.SYNCHRONOUS, _ -> {}));
        WorldLoopExtension.settle(executor);
        assertThat(onlineStatus(player))
                .as("online status in the game, without a client")
                .isEqualTo("DETACHED");

        unanswered = 2;
        logout(player);
        for (int second = 0; second < 5; second++) {
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.settle(executor);
        }

        assertThat(unanswered).isZero();
        assertThat(onlineStatus(player)).as("online status after the logout").isEqualTo("OFFLINE");
    }

    @Test
    void logout_shouldStoreTheQuestsAndTheReentryLocks_forTheNextLogin() {
        final UUID characterId = storedCharacter();
        final Instant unlocked = WorldLoopExtension.WALL_START.plusSeconds(3_600);
        final Player before = login(characterId);
        progressQuest(before);
        WorldLoopExtension.runInPass(() -> Reentries.lock(before, 80, unlocked.toEpochMilli()));
        logout(before);

        final Player after = login(characterId);

        WorldLoopExtension.runInPass(() -> {
            QuestLog.open(after);
            assertThat(QuestLog.stateOf(after, QUEST).isStarted()).isTrue();
            assertThat(QuestLog.variablesOf(after, QUEST))
                    .containsEntry("cond", "2")
                    .containsEntry("kills", "3")
                    .containsEntry("note", null);
            assertThat(Reentries.lockedUntil(after, 80)).isEqualTo(unlocked.toEpochMilli());
        });
    }

    @Test
    void refreshSlots_shouldListTheCommittedRows_whenTheLogoutSaveIsInFlight() {
        final UUID characterId = storedCharacter();
        final Player player = login(characterId);
        final GameClient client = client(characterId);
        final CharacterService characters = new CharacterService(
                slots(), new CharacterSummaries(registry, mock(PunishmentManager.class)), queries, registry);

        WorldLoopExtension.runInPass(() -> {
            player.setPvpKills(7);
            Disconnection.of(player).storeAndDelete();
            characters.refreshSlots(client);
        });
        settleNewestFirst();

        final ArgumentCaptor<List<CharacterSummary>> listed = ArgumentCaptor.captor();
        verify(client).setCharSelection(listed.capture());
        assertThat(listed.getValue()).extracting(CharacterSummary::pvpKills).containsExactly(7);
        assertThat(probe.statementsOnLoop()).as("statements on the loop").isEmpty();
    }

    /** The ground gives back after a restart what lay there, and an item is never in two places or in none. */
    @Nested
    class ItemsOnTheGround {
        private final Npc monster = mock(Npc.class);
        private ItemsOnGroundManager ground;
        private boolean saveDroppedItem;
        private Set<Integer> protectedItems;

        @BeforeEach
        void startTheGround() {
            saveDroppedItem = GeneralConfig.SAVE_DROPPED_ITEM;
            protectedItems = GeneralConfig.LIST_PROTECTED_ITEMS;
            GeneralConfig.SAVE_DROPPED_ITEM = true;
            GeneralConfig.LIST_PROTECTED_ITEMS = Set.of();
            bound.add(bind(MercTicketManager.class, mock(MercTicketManager.class)));
            restart();
        }

        @AfterEach
        void clearTheGround() {
            GeneralConfig.SAVE_DROPPED_ITEM = saveDroppedItem;
            GeneralConfig.LIST_PROTECTED_ITEMS = protectedItems;
            forgetTheWorld();
            JDBC.sql("DELETE FROM items WHERE location = 'VOID'").update();
        }

        @Test
        void dropItem_shouldComeBackWhereItLay_whenTheServerDiesAfterTheSaveOfTheDropper() {
            final Player dropper = login(storedCharacter());
            final UUID stone = drop(dropper, STONE_ID, 1);
            save(dropper);

            restart();

            assertThat(onGround(stone)).isEqualTo("10 20 30 x1");
            assertThat(carried(dropper, STONE_ID)).isZero();
        }

        @Test
        void dropItem_shouldLeaveTheItemWithTheDropper_whenTheServerDiesBeforeTheSave() {
            final Player dropper = login(storedCharacter());
            final UUID stone = drop(dropper, STONE_ID, 1);

            restart();

            assertThat(onGround(stone)).isNull();
            assertThat(carried(dropper, STONE_ID)).isEqualTo(1);
        }

        @Test
        void dropItem_shouldDivideTheStack_whenPartOfItIsDropped() {
            final Player dropper = login(storedCharacter());
            final UUID arrows = drop(dropper, ARROW_ID, 4);

            restart();
            assertThat(onGround(arrows)).as("nothing is saved yet").isNull();
            assertThat(carried(dropper, ARROW_ID)).isEqualTo(10);

            save(dropper);
            restart();
            assertThat(onGround(arrows)).isEqualTo("10 20 30 x4");
            assertThat(carried(dropper, ARROW_ID)).isEqualTo(6);
        }

        @Test
        void dropItem_shouldStayOnTheGround_whenTheDropperLeavesTheGame() {
            final Player dropper = login(storedCharacter());
            final UUID stone = drop(dropper, STONE_ID, 1);

            logout(dropper);
            restart();

            assertThat(onGround(stone)).isEqualTo("10 20 30 x1");
        }

        @Test
        void take_shouldMoveTheRow_whenAnotherPlayerTakesASavedItem() {
            final Player dropper = login(storedCharacter());
            final Player picker = login(insertCharacter());
            final UUID stone = drop(dropper, STONE_ID, 1);
            save(dropper);

            pickUp(picker, stone);
            WorldLoopExtension.settle(executor);
            restart();

            assertThat(onGround(stone)).isNull();
            assertThat(carried(picker, STONE_ID)).isEqualTo(1);
            assertThat(placesOfOwnedItems()).isZero();
        }

        @Test
        void take_shouldGrowTheStackAndDeleteTheRow_whenThePickerCarriesTheSame() {
            final Player dropper = login(storedCharacter());
            final Player picker = login(storedCharacter());
            final UUID arrows = drop(dropper, ARROW_ID, 4);
            save(dropper);

            pickUp(picker, arrows);
            WorldLoopExtension.settle(executor);
            restart();

            assertThat(onGround(arrows)).isNull();
            assertThat(carried(picker, ARROW_ID)).isEqualTo(14);
            assertThat(carried(dropper, ARROW_ID)).isEqualTo(6);
        }

        @Test
        void take_shouldMoveTheRow_whenTheItemCameBackWithARestart() {
            final Player dropper = login(storedCharacter());
            final UUID stone = drop(dropper, STONE_ID, 1);
            logout(dropper);
            restart();
            final Player picker = login(insertCharacter());

            pickUp(picker, stone);
            WorldLoopExtension.settle(executor);
            restart();

            assertThat(onGround(stone)).isNull();
            assertThat(carried(picker, STONE_ID)).isEqualTo(1);
        }

        @Test
        void dropMe_shouldBeWrittenOnlyOnceItHasLain_whenAMonsterDropsTheItem() {
            final Item loot = loot(monster);

            WorldLoopExtension.passAfter(Duration.ofSeconds(29));
            WorldLoopExtension.settle(executor);
            assertThat(rowsOnGround()).as("after 29 s").isZero();

            WorldLoopExtension.passAfter(Duration.ofSeconds(6));
            WorldLoopExtension.settle(executor);
            final UUID id = idOf(loot);
            restart();
            assertThat(onGround(id)).isEqualTo("10 20 30 x1");
        }

        @Test
        void dropMe_shouldNeverBeWritten_whenTheLootIsPickedUpAtOnce() {
            final Player picker = login(insertCharacter());
            final Item loot = loot(monster);

            WorldLoopExtension.runInPass(() -> GroundItems.take(picker, loot));
            WorldLoopExtension.passAfter(Duration.ofSeconds(35));
            WorldLoopExtension.settle(executor);

            assertThat(rowsOnGround()).isZero();
        }

        @Test
        void take_shouldTakeOverTheRow_whenTheFirstWriteOfTheLootIsStillRunning() {
            final Player picker = login(insertCharacter());
            final Item loot = loot(monster);
            WorldLoopExtension.passAfter(Duration.ofSeconds(35));
            assertThat(executor).as("the write of the loot").isNotEmpty();
            final UUID id = idOf(loot);

            pickUp(picker, id);
            WorldLoopExtension.settle(executor);
            restart();

            assertThat(onGround(id)).isNull();
            assertThat(carried(picker, STONE_ID)).isEqualTo(1);
            assertThat(placesOfOwnedItems()).isZero();
        }

        @Test
        void decayMe_shouldDeleteTheRow_whenSavedLootVanishes() {
            final Item loot = loot(monster);
            WorldLoopExtension.passAfter(Duration.ofSeconds(35));
            WorldLoopExtension.settle(executor);
            assertThat(rowsOnGround()).isEqualTo(1);

            WorldLoopExtension.runInPass(loot::decayMe);
            WorldLoopExtension.settle(executor);

            assertThat(rowsOnGround()).isZero();
            assertThat(count("SELECT count(*) FROM items WHERE id = ?", idOf(loot)))
                    .isZero();
        }

        @Test
        void saveAll_shouldWriteTheFreshestLoot_whenTheServerStops() {
            final Item loot = loot(monster);

            WorldLoopExtension.runInPass(ground::saveAll);
            WorldLoopExtension.settle(executor);
            final UUID id = idOf(loot);
            restart();

            assertThat(onGround(id)).isEqualTo("10 20 30 x1");
        }

        /** An auto-player would go on picking up, and the stop would never see its moves end. */
        @Test
        void take_shouldLeaveTheItem_whenTheLastSavesHaveBegun() {
            final Player dropper = login(storedCharacter());
            final Player picker = login(storedCharacter());
            final UUID arrows = drop(dropper, ARROW_ID, 4);

            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().saveAll(() -> {}));
            pickUp(picker, arrows);
            WorldLoopExtension.settle(executor);
            restart();

            assertThat(onGround(arrows)).isEqualTo("10 20 30 x4");
            assertThat(carried(picker, ARROW_ID)).isEqualTo(10);
        }

        @Test
        void dropMe_shouldNotBeKept_whenAMonsterDropsTheItemInAnInstance() {
            when(monster.getInstanceId()).thenReturn(7);
            when(InstanceManager.getInstance().getInstance(7)).thenReturn(mock(Instance.class));

            final Item loot = loot(monster);

            assertThat(WorldLoopExtension.callInPass(loot::isKeptOnGround)).isFalse();
        }

        /** Its castle puts a mercenary ticket back: kept here as well, it would come back twice (#377). */
        @Test
        void dropMe_shouldNotBeKept_whenNobodyDropsTheItem() {
            final Item ticket = loot(null);

            assertThat(WorldLoopExtension.callInPass(ticket::isKeptOnGround)).isFalse();
        }

        @Test
        void dropItem_shouldNotComeBack_whenTheItemIsACursedWeapon() {
            final Player dropper = login(storedCharacter());
            when(CursedWeaponsManager.getInstance().isCursed(STONE_ID)).thenReturn(true);
            final UUID weapon = drop(dropper, STONE_ID, 1);
            save(dropper);

            restart();

            assertThat(onGround(weapon)).isNull();
            assertThat(carried(dropper, STONE_ID)).isZero();
            assertThat(count("SELECT count(*) FROM items WHERE id = ?", weapon)).isZero();
        }

        @Test
        void load_shouldForgetTheGround_whenSavingIsOff() {
            final Player dropper = login(storedCharacter());
            final UUID stone = drop(dropper, STONE_ID, 1);
            save(dropper);
            GeneralConfig.SAVE_DROPPED_ITEM = false;

            restart();

            assertThat(onGround(stone)).isNull();
            assertThat(count("SELECT count(*) FROM items WHERE id = ?", stone)).isZero();
        }

        private UUID drop(Player dropper, int itemTemplateId, long count) {
            final Item dropped = WorldLoopExtension.callInPass(() -> dropper.dropItem(
                    ItemProcessType.DROP,
                    dropper.getInventory().getItemByItemId(itemTemplateId).getObjectId(),
                    count,
                    10,
                    20,
                    30,
                    null,
                    false,
                    false));
            return idOf(dropped);
        }

        private Item loot(Creature dropper) {
            return WorldLoopExtension.callInPass(() -> {
                final Item loot = ItemManager.createItem(ItemProcessType.QUEST, STONE_ID, 1, null, null);
                loot.dropMe(dropper, 10, 20, 30);
                return loot;
            });
        }

        private void pickUp(Player picker, UUID item) {
            WorldLoopExtension.runInPass(
                    () -> GroundItems.take(picker, (Item) World.findObject(registry.handleOf(item))));
        }

        private void save(Player player) {
            final List<SaveOutcome> outcomes = new ArrayList<>();
            WorldLoopExtension.runInPass(() ->
                    WorldPartition.writeBehind().save(player.getCharacterId(), CommitMode.SYNCHRONOUS, outcomes::add));
            WorldLoopExtension.settle(executor);
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        }

        /** What was not committed is lost: the ground is read from the database alone. */
        private void restart() {
            forgetTheWorld();
            ground = new ItemsOnGroundManager(itemRows);
            when(ItemsOnGroundManager.getInstance()).thenReturn(ground);
            WorldLoopExtension.runInPass(ground::load);
        }

        private void forgetTheWorld() {
            WorldLoopExtension.runInPass(() -> World.getVisibleObjects().stream()
                    .filter(Item.class::isInstance)
                    .toList()
                    .forEach(World::removeObject));
        }

        private UUID idOf(Item item) {
            return WorldLoopExtension.callInPass(() -> item.getPersistentId());
        }

        private String onGround(UUID itemId) {
            return WorldLoopExtension.callInPass(() -> World.findObject(registry.handleOf(itemId)) instanceof Item item
                    ? "%d %d %d x%d".formatted(item.getX(), item.getY(), item.getZ(), item.getCount())
                    : null);
        }

        private long carried(Player player, int itemTemplateId) {
            return JDBC.sql("""
                SELECT coalesce(sum(count), 0) FROM items WHERE owner_id = ? AND item_template_id = ?\
                """)
                    .param(WorldLoopExtension.callInPass(player::getCharacterId))
                    .param(itemTemplateId)
                    .query(Long.class)
                    .single();
        }

        private long rowsOnGround() {
            return count("SELECT count(*) FROM ground_items");
        }

        private long placesOfOwnedItems() {
            return count("""
                SELECT count(*) FROM ground_items g JOIN items i ON i.id = g.item_id
                WHERE i.location <> 'VOID' OR i.owner_id IS NOT NULL\
                """);
        }

        private long count(String sql, Object... params) {
            return JDBC.sql(sql).params(params).query(Long.class).single();
        }
    }

    private void useItem(Player player) {
        WorldLoopExtension.runInPass(() -> ItemTransfers.take(
                ItemProcessType.NONE, player, player.getInventory().getItemByItemId(POTION_ID), 1, null));
    }

    private void dropItem(Player player) {
        WorldLoopExtension.runInPass(() -> {
            final Item stone = player.getInventory().getItemByItemId(STONE_ID);
            player.dropItem(ItemProcessType.DROP, stone.getObjectId(), 1, 0, 0, 0, null, false, false);
        });
    }

    private void learnSkill(Player player) {
        final Skill skill = skill(1177, 1);
        WorldLoopExtension.runInPass(() -> player.addSkill(skill, true));
    }

    private void registerShortcut(Player player) {
        WorldLoopExtension.runInPass(() -> Shortcuts.put(player, new Shortcut(3, ShortcutType.ACTION, 2, -1, false)));
    }

    private void registerMacro(Player player) {
        WorldLoopExtension.runInPass(() -> Macros.put(player, new Macro(1000, 2, "Heal", "Heals", "HL", List.of())));
    }

    private void progressQuest(Player player) {
        final Quest quest = mock(Quest.class);
        when(quest.getName()).thenReturn(QUEST);
        when(ScriptManager.getInstance().getScript(QUEST)).thenReturn(quest);
        when(quest.getQuestState(any(), anyBoolean())).thenAnswer(call -> QuestLog.stateOf(call.getArgument(0), QUEST));
        WorldLoopExtension.runInPass(() -> {
            QuestLog.open(player);
            final QuestState state = new QuestState(quest, player, State.CREATED);
            state.setState(State.STARTED);
            state.setCond(2);
            state.set("kills", "3");
            state.set("note", null);
        });
    }

    private void switchClass(Player player) {
        WorldLoopExtension.runInPass(() -> {
            player.setActiveClass(1);
            player.setActiveClass(0);
        });
    }

    private void addFriend(Player player) {
        final Player friend = login(storedCharacter());
        WorldLoopExtension.runInPass(
                () -> CharacterRelationsManager.getInstance().addFriendship(player, friend));
        WorldLoopExtension.settle(executor);
        logout(friend);
    }

    private void deleteOfflineFriend(Player player) {
        final Player friend = offlineFriend(player);
        WorldLoopExtension.runInPass(() ->
                CharacterRelationsManager.getInstance().removeFriendship(player, friend.getObjectId(), notified -> {}));
        WorldLoopExtension.settle(executor);

        assertThat(relations(WorldLoopExtension.callInPass(friend::getCharacterId)))
                .as("relations of the offline friend")
                .isZero();
    }

    private void listFriends(Player player) {
        final Player friend = offlineFriend(player);
        final int friendHandle = WorldLoopExtension.callInPass(friend::getObjectId);
        final List<Map<Integer, CharacterSummaryRow>> answers = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> CharacterRelationsManager.getInstance()
                .findSummaries(player.getFriendList(), stored -> {
                    new FriendListExtended(player, stored);
                    answers.add(stored);
                }));
        WorldLoopExtension.settle(executor);

        assertThat(answers)
                .singleElement()
                .satisfies(stored -> assertThat(stored).containsOnlyKeys(friendHandle));
    }

    private void blockAndUnblock(Player player) {
        final Player target = login(storedCharacter());
        logout(target);
        WorldLoopExtension.runInPass(() -> {
            BlockList.addToBlockList(player, target.getObjectId());
            BlockList.sendListToOwner(player);
            BlockList.removeFromBlockList(player, target.getObjectId());
        });
        WorldLoopExtension.settle(executor);
    }

    private Player offlineFriend(Player player) {
        final Player friend = login(storedCharacter());
        WorldLoopExtension.runInPass(
                () -> CharacterRelationsManager.getInstance().addFriendship(player, friend));
        WorldLoopExtension.settle(executor);
        logout(friend);
        return friend;
    }

    private static int relations(UUID characterId) {
        return JDBC.sql("SELECT count(*) FROM character_relations WHERE character_id = ?")
                .param(characterId)
                .query(Integer.class)
                .single();
    }

    private void sendMail(Player player) {
        WorldLoopExtension.runInPass(() -> sendMailOnLoop(player));
    }

    private void sendMailOnLoop(Player player) {
        final Item arrows = player.getInventory().getItemByItemId(ARROW_ID);
        final Item adena = player.getInventory().getAdenaInstance();
        final Reservation reservation =
                reserved(mailItems.reserve(player.getObjectId(), List.of(new ItemCount(arrows.getObjectId(), 4)), 100));
        mailItems.applyOutgoing(
                reservation,
                List.of(
                        committed(player, arrows, ARROW_ID, 6, arrows.getVersion() + 1),
                        committed(player, adena, Inventory.ADENA_ID, 900, adena.getVersion() + 1)));
    }

    private void receiveMail(Player player) {
        final UUID stoneId = insertItem(WorldLoopExtension.callInPass(player::getCharacterId), STONE_ID, 1);
        WorldLoopExtension.runInPass(() -> receiveMailOnLoop(player, stoneId));
    }

    private void receiveMailOnLoop(Player player, UUID stoneId) {
        final IncomingTargets targets = reserved(mailItems.incomingTargets(
                player.getObjectId(),
                HolderType.INVENTORY,
                List.of(AttachmentSnapshot.builder()
                        .itemTemplateId(STONE_ID)
                        .count(1)
                        .enchantOptions(List.of())
                        .build()),
                0));
        final UUID characterId = player.getCharacterId();
        mailItems.applyIncoming(
                targets,
                List.of(CommittedItem.builder()
                        .itemId(stoneId)
                        .ownerId(characterId)
                        .location(ItemLocation.INVENTORY)
                        .locationSlot(0)
                        .itemTemplateId(STONE_ID)
                        .count(1)
                        .elementals(List.of())
                        .arrived(1L)
                        .version(1)
                        .build()));
    }

    private static <T> T reserved(ReserveResult<T> result) {
        assertThat(result).isInstanceOf(ReserveResult.Reserved.class);
        return ((ReserveResult.Reserved<T>) result).value();
    }

    private CommittedItem committed(Player player, Item item, int itemTemplateId, long count, long version) {
        return CommittedItem.builder()
                .itemId(item.getPersistentId())
                .ownerId(player.getCharacterId())
                .location(ItemLocation.INVENTORY)
                .itemTemplateId(itemTemplateId)
                .count(count)
                .elementals(List.of())
                .version(version)
                .build();
    }

    private String onlineStatus(Player player) {
        return JDBC.sql("SELECT online_status FROM characters WHERE id = ?")
                .param(WorldLoopExtension.callInPass(player::getCharacterId))
                .query(String.class)
                .single();
    }

    private UUID storedCharacter() {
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

    private Player login(UUID characterId) {
        final Player[] built = new Player[1];
        WorldLoopExtension.runInPass(() -> loader.load(characterId, client(characterId), player -> {
            World.addObject(player);
            built[0] = player;
        }));
        WorldLoopExtension.settle(executor);
        assertThat(built[0]).as("player of %s", characterId).isNotNull();
        loggedIn.add(built[0]);
        return built[0];
    }

    private void logout(Player player) {
        WorldLoopExtension.runInPass(() -> Disconnection.of(player).storeAndDelete());
        WorldLoopExtension.settle(executor);
    }

    // The task executor runs its tasks in parallel, so a task submitted later may overtake an earlier one.
    private void settleNewestFirst() {
        while (true) {
            WorldLoopExtension.passAfter(Duration.ZERO);
            // The second pass runs the work the first one deferred to its next pass.
            WorldLoopExtension.passAfter(Duration.ZERO);
            if (executor.isEmpty()) {
                return;
            }
            while (!executor.isEmpty()) {
                executor.pollLast().run();
            }
        }
    }

    private CharacterSlots slots() {
        return new CharacterSlots(characterRows, data.repository(CharacterSubclassRepository.class), itemRows);
    }

    private GameClient client(UUID characterId) {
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
    private static <T> MockedStatic<T> bind(Class<T> type, Object instance) {
        final MockedStatic<T> mocked = mockStatic(type);
        mocked.when(() -> type.getMethod("getInstance").invoke(null)).thenReturn(instance);
        return mocked;
    }

    private Skill skill(int id, int level) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(level);
        when(skills.getSkill(id, level)).thenReturn(skill);
        return skill;
    }

    private CharacterParts parts() {
        return new CharacterParts(
                data.template(),
                characterRows,
                data.repository(CharacterSubclassRepository.class),
                data.repository(CharacterSkillRepository.class),
                data.repository(CharacterSkillSaveRepository.class),
                List.of(quests, reentries, macros),
                data.repository(CharacterVariableRepository.class),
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

    private static EtcItem template(int itemTemplateId, boolean stackable) {
        return new EtcItem(new StatSet(
                Map.of("item_id", itemTemplateId, "name", "Item " + itemTemplateId, "is_stackable", stackable)));
    }
}
