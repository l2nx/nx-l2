/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.mail.ItemCount;
import app.l2nx.engine.mail.MailItems;
import app.l2nx.engine.mail.Reservation;
import app.l2nx.engine.mail.ReserveResult;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.highfive.block.Blocks;
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.CharacterSummaries;
import app.l2nx.highfive.character.repository.CharacterSlots;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.data.EmptyDatapackExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.friend.view.FriendView;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.item.repository.CommittedItem;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.mail.WorldMailItemsAccess;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.Macros;
import app.l2nx.highfive.shortcut.Shortcut;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.subclass.Subclasses;
import app.l2nx.highfive.territory.WarPoint;
import app.l2nx.highfive.territory.WarPointsOfPlayers;
import app.l2nx.highfive.territory.model.WarPoints;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

/** A character played from login to logout: no path runs a statement on the world loop. */
@ExtendWith({PlayerInventoryHooksExtension.class, EmptyDatapackExtension.class})
@ResourceLock("GameSettings.ITEM")
class CharacterLoopJdbcTest extends CharacterLoopFixture {
    private static final String QUEST = "Q00999_Progress";
    private static final Instant WAR = WorldLoopExtension.WALL_START.minusSeconds(3_600);
    private static final Instant UNLOCKED = WorldLoopExtension.WALL_START.plusSeconds(3_600);

    private final MailItems mailItems = WorldMailItemsAccess.create(registry);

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
                Named.of("friend add", CharacterLoopJdbcTest::offlineFriend),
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
        final Player before = login(characterId);
        progressQuest(before);
        WorldLoopExtension.runInPass(() -> Reentries.lock(before, 80, UNLOCKED.toEpochMilli()));
        logout(before);

        final Player after = login(characterId);

        WorldLoopExtension.runInPass(() -> {
            QuestLog.open(after);
            assertThat(QuestLog.stateOf(after, QUEST).isStarted()).isTrue();
            assertThat(QuestLog.variablesOf(after, QUEST))
                    .containsEntry("cond", "2")
                    .containsEntry("kills", "3")
                    .containsEntry("note", null);
            assertThat(Reentries.lockedUntil(after, 80)).isEqualTo(UNLOCKED.toEpochMilli());
        });
    }

    @Test
    void lock_shouldWaitForTheNextLogin_whenTheCharacterHasLeft() {
        final UUID characterId = storedCharacter();
        final Player before = login(characterId);
        logout(before);

        WorldLoopExtension.runInPass(() -> Reentries.lock(before.getObjectId(), 80, UNLOCKED.toEpochMilli()));
        WorldLoopExtension.settle(executor);

        assertLocked(login(characterId));
        assertThat(probe.statementsOnLoop()).as("statements on the loop").isEmpty();
    }

    @Test
    void lock_shouldHold_whenTheCharacterEntersBeforeItIsWritten() {
        final UUID characterId = storedCharacter();
        final int handle = registry.handleOf(characterId);
        final GameClient client = client(characterId);
        final List<Player> entered = new ArrayList<>();

        WorldLoopExtension.runInPass(() -> {
            Reentries.lock(handle, 80, UNLOCKED.toEpochMilli());
            startLogin(characterId, client, entered);
        });
        settleNewestFirst();

        assertThat(entered).hasSize(1);
        assertLocked(entered.getFirst());
    }

    @Test
    void lock_shouldHold_whenItComesWhileTheCharacterIsRead() {
        final UUID characterId = storedCharacter();
        final int handle = registry.handleOf(characterId);
        final GameClient client = client(characterId);
        final List<Player> entered = new ArrayList<>();

        WorldLoopExtension.runInPass(() -> {
            startLogin(characterId, client, entered);
            Reentries.lock(handle, 80, UNLOCKED.toEpochMilli());
        });
        settleNewestFirst();

        assertThat(entered).hasSize(1);
        // The client has loaded the world: a change that came meanwhile waits for this.
        WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().entered(characterId, entered.getFirst()));
        assertLocked(entered.getFirst());
    }

    @Test
    void lock_shouldHold_whenItComesBeforeTheLastSaveIsWritten() {
        final UUID characterId = storedCharacter();
        final Player before = login(characterId);

        WorldLoopExtension.runInPass(() -> {
            Disconnection.of(before).storeAndDelete();
            Reentries.lock(before.getObjectId(), 80, UNLOCKED.toEpochMilli());
        });
        settleNewestFirst();

        assertLocked(login(characterId));
    }

    private static void assertLocked(Player player) {
        assertThat(WorldLoopExtension.callInPass(() -> Reentries.lockedUntil(player, 80)))
                .isEqualTo(UNLOCKED.toEpochMilli());
    }

    @Test
    void refreshSlots_shouldListTheCommittedRows_whenTheLogoutSaveIsInFlight() {
        final UUID characterId = storedCharacter();
        final Player player = login(characterId);
        final GameClient client = client(characterId);
        final CharacterService characters = new CharacterService(
                slots(), new CharacterSummaries(registry, mock(PunishmentManager.class)), lobby, registry);

        WorldLoopExtension.runInPass(() -> {
            Kills.setWon(player, 7);
            Disconnection.of(player).storeAndDelete();
            characters.refreshSlots(client);
        });
        settleNewestFirst();

        final ArgumentCaptor<List<CharacterSummary>> listed = ArgumentCaptor.captor();
        verify(client).setCharSelection(listed.capture());
        assertThat(listed.getValue()).extracting(CharacterSummary::pvpKills).containsExactly(7);
        assertThat(probe.statementsOnLoop()).as("statements on the loop").isEmpty();
    }

    private void useItem(Player player) {
        WorldLoopExtension.runInPass(() -> ItemTransfers.take(
                ItemProcessType.NONE, player, player.getInventory().getItemByItemId(POTION_ID), 1, null));
    }

    private void dropItem(Player player) {
        WorldLoopExtension.runInPass(() -> {
            final Item stone = player.getInventory().getItemByItemId(STONE_ID);
            GroundItems.put(player, stone, 1, 0, 0, 0);
        });
    }

    private void learnSkill(Player player) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(1177);
        when(skill.getLevel()).thenReturn(1);
        when(skills.getSkill(1177, 1)).thenReturn(skill);
        WorldLoopExtension.runInPass(() -> LearnedSkills.learn(player, skill));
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
            Subclasses.change(player, 1);
            Subclasses.change(player, 0);
        });
    }

    private void deleteOfflineFriend(Player player) {
        final Player friend = offlineFriend(player);
        WorldLoopExtension.runInPass(() -> Friendships.getInstance().end(player, friend.getObjectId()));
        WorldLoopExtension.settle(executor);

        assertThat(relations(WorldLoopExtension.callInPass(friend::getCharacterId)))
                .as("relations of the offline friend")
                .isZero();
    }

    @Test
    void deletedCharacter_shouldLeaveTheFriendsOfWhoIsInTheWorld() {
        final Player player = login(storedCharacter());
        final Player friend = offlineFriend(player);
        final List<Boolean> deleted = new ArrayList<>();

        WorldLoopExtension.runInPass(
                () -> PlayerPersistenceManager.getInstance().deleteCharacter(friend.getObjectId(), deleted::add));
        WorldLoopExtension.settle(executor);

        assertThat(deleted).containsExactly(true);
        assertThat(WorldLoopExtension.callInPass(() -> FriendLists.of(player))).isEmpty();
        logout(player);
        assertThat(relations(WorldLoopExtension.callInPass(player::getCharacterId)))
                .isZero();
    }

    /** What a window of the character stores, without a logout. */
    @Test
    void warPoints_shouldBeThereAfterAKill_inTheMiddleOfAWar() {
        final Player player = login(storedCharacter());
        final UUID characterId = WorldLoopExtension.callInPass(player::getCharacterId);

        WorldLoopExtension.runInPass(() -> {
            WarPointsOfPlayers.add(player, WAR, 81, WarPoint.PLAYER_KILL);
            WorldPartition.writeBehind().save(characterId, CommitMode.PERIODIC, _ -> {});
        });
        WorldLoopExtension.settle(executor);

        assertThat(pointRows.findById(characterId).orElseThrow().points())
                .isEqualTo(WarPoints.builder()
                        .warStartedAt(WAR)
                        .territoryId(81)
                        .playerKills(1)
                        .build());
    }

    @Nested
    class AKillBetweenTwoWrites {
        /** The character is in a move with another one at that moment, as after a trade. */
        @Test
        void warPoints_shouldGoWithWhatIsGivenForThem_thoughTheCharacterHasJustTraded() {
            final Player player = login(storedCharacter());
            final Player partner = login(storedCharacter());
            final UUID characterId = WorldLoopExtension.callInPass(player::getCharacterId);
            WorldLoopExtension.runInPass(() -> {
                WarPointsOfPlayers.add(player, WAR, 81, WarPoint.WARD);
                WorldPartition.writeBehind().save(characterId, CommitMode.PERIODIC, _ -> {});
            });
            WorldLoopExtension.settle(executor);
            final long before = stored(characterId, STONE_ID);

            WorldLoopExtension.runInPass(() -> {
                WorldPartition.writeBehind().link(List.of(characterId, partner.getCharacterId()), List.of());
                player.getInventory().addItem(ItemProcessType.REWARD, STONE_ID, 8, player, null);
                WarPointsOfPlayers.take(player);
            });

            for (int pass = 0; pass < 20; pass++) {
                WorldLoopExtension.runInPass(() -> {});
                while (!executor.isEmpty()) {
                    executor.poll().run();
                    assertThat(pointRows.existsById(characterId))
                            .as("either the points or what is given for them")
                            .isEqualTo(stored(characterId, STONE_ID) == before);
                }
            }
            assertThat(pointRows.existsById(characterId)).isFalse();
        }

        private static long stored(UUID characterId, int template) {
            return JDBC.sql("SELECT coalesce(sum(count), 0) FROM items WHERE owner_id = ? AND item_template_id = ?")
                    .param(characterId)
                    .param(template)
                    .query(Long.class)
                    .single();
        }

        /** After each write the server could die: what the database holds then is what both have after the start. */
        private void writeOneByOne(UUID player, UUID friend) {
            for (int pass = 0; pass < 20; pass++) {
                WorldLoopExtension.runInPass(() -> {});
                while (!executor.isEmpty()) {
                    executor.poll().run();
                    assertThat(isStored(player, friend))
                            .as("both sides or none")
                            .isEqualTo(isStored(friend, player));
                }
            }
        }

        private static boolean isStored(UUID player, UUID friend) {
            return JDBC.sql("""
                    SELECT EXISTS (SELECT 1 FROM character_relations
                    WHERE character_id = ? AND target_character_id = ? AND relation = 'FRIEND')\
                    """)
                    .param(player)
                    .param(friend)
                    .query(Boolean.class)
                    .single();
        }

        @Test
        void friendship_shouldBeginAndEndForBoth_whenBothAreInTheWorld() {
            final Player player = login(storedCharacter());
            final Player friend = login(storedCharacter());
            final UUID playerId = WorldLoopExtension.callInPass(player::getCharacterId);
            final UUID friendId = WorldLoopExtension.callInPass(friend::getCharacterId);

            WorldLoopExtension.runInPass(() -> Friendships.getInstance().begin(player, friend));
            writeOneByOne(playerId, friendId);
            assertThat(isStored(playerId, friendId)).isTrue();

            WorldLoopExtension.runInPass(() -> Friendships.getInstance().end(player, friend.getObjectId()));
            writeOneByOne(playerId, friendId);
            assertThat(isStored(playerId, friendId)).isFalse();
        }

        @Test
        void friendship_shouldEndForBoth_whenTheFriendIsNotInTheWorld() {
            final Player player = login(storedCharacter());
            final Player friend = offlineFriend(player);
            final UUID playerId = WorldLoopExtension.callInPass(player::getCharacterId);
            final UUID friendId = WorldLoopExtension.callInPass(friend::getCharacterId);
            assertThat(isStored(playerId, friendId)).isTrue();

            WorldLoopExtension.runInPass(() -> Friendships.getInstance().end(player, friend.getObjectId()));
            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.inFlightAggregates().isInFlight(friendId)))
                    .as("the friend waits with entering")
                    .isTrue();
            writeOneByOne(playerId, friendId);

            assertThat(isStored(playerId, friendId)).isFalse();
            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.inFlightAggregates().isInFlight(friendId)))
                    .isFalse();
        }

        // The rows were deleted beside the saves of the two, which would take the new friendship for stored.
        @Test
        void friendship_shouldBeginForBoth_rightAfterItHasEnded() {
            final Player player = login(storedCharacter());
            final Player friend = login(storedCharacter());
            final UUID playerId = WorldLoopExtension.callInPass(player::getCharacterId);
            final UUID friendId = WorldLoopExtension.callInPass(friend::getCharacterId);
            WorldLoopExtension.runInPass(() -> Friendships.getInstance().begin(player, friend));
            WorldLoopExtension.settle(executor);
            WorldLoopExtension.runInPass(() -> Friendships.getInstance().end(player, friend.getObjectId()));
            writeOneByOne(playerId, friendId);
            assertThat(isStored(playerId, friendId)).isFalse();

            WorldLoopExtension.runInPass(() -> Friendships.getInstance().begin(player, friend));
            writeOneByOne(playerId, friendId);

            assertThat(isStored(playerId, friendId)).isTrue();
            assertThat(isStored(friendId, playerId)).isTrue();
        }

        // Each end waits for the one before, which holds the player, and no longer.
        @Test
        void friendships_shouldAllEnd_withoutAPause() {
            final Player player = login(storedCharacter());
            final List<Player> friends =
                    IntStream.range(0, 3).mapToObj(_ -> offlineFriend(player)).toList();

            WorldLoopExtension.runInPass(
                    () -> friends.forEach(friend -> Friendships.getInstance().end(player, friend.getObjectId())));
            WorldLoopExtension.settle(executor);

            assertThat(WorldLoopExtension.callInPass(() -> FriendLists.of(player)))
                    .isEmpty();
            assertThat(relations(WorldLoopExtension.callInPass(player::getCharacterId)))
                    .isZero();
        }

        // The player leaves and the friend enters while the end is on its way.
        @Test
        void friendship_shouldEndForBoth_whenTheFriendIsLoadedOnly_andThePlayerLeaves() {
            final Player player = login(storedCharacter());
            final Player friend = login(storedCharacter());
            final UUID playerId = WorldLoopExtension.callInPass(player::getCharacterId);
            final UUID friendId = WorldLoopExtension.callInPass(friend::getCharacterId);
            WorldLoopExtension.runInPass(() -> Friendships.getInstance().begin(player, friend));
            WorldLoopExtension.settle(executor);
            assertThat(isStored(playerId, friendId)).isTrue();

            WorldLoopExtension.runInPass(() -> {
                Friendships.getInstance().end(player, friend.getObjectId());
                Friendships.getInstance().end(player, friend.getObjectId());
                Disconnection.of(player).storeAndDelete();
            });
            writeOneByOne(playerId, friendId);
            WorldLoopExtension.settle(executor);

            assertThat(isStored(playerId, friendId)).isFalse();
            assertThat(WorldLoopExtension.callInPass(() -> FriendLists.of(friend)))
                    .isEmpty();
            logout(friend);
            assertThat(isStored(friendId, playerId)).isFalse();
        }
    }

    private void listFriends(Player player) {
        final Player friend = offlineFriend(player);
        final int friendHandle = WorldLoopExtension.callInPass(friend::getObjectId);
        final List<List<FriendView>> answers = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> Friendships.getInstance().read(player, answers::add));
        WorldLoopExtension.settle(executor);

        assertThat(answers)
                .singleElement()
                .satisfies(friends -> assertThat(friends).singleElement().satisfies(view -> {
                    assertThat(view.handle()).isEqualTo(friendHandle);
                    assertThat(view.level()).isPositive();
                }));
    }

    private void blockAndUnblock(Player player) {
        final Player target = login(storedCharacter());
        logout(target);
        WorldLoopExtension.runInPass(() -> {
            Blocks.getInstance().block(player, target.getName());
            Blocks.getInstance().list(player);
            Blocks.getInstance().unblock(player, target.getObjectId());
        });
        WorldLoopExtension.settle(executor);
    }

    private Player offlineFriend(Player player) {
        final Player friend = login(storedCharacter());
        WorldLoopExtension.runInPass(() -> Friendships.getInstance().begin(player, friend));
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
}
