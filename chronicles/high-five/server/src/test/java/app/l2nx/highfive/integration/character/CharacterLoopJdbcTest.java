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
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.CharacterSummaries;
import app.l2nx.highfive.character.repository.CharacterSlots;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.repository.CommittedItem;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.mail.WorldMailItemsAccess;
import app.l2nx.highfive.managers.CharacterRelationsManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendListExtended;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.model.CharacterSummaryRow;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.Macros;
import app.l2nx.highfive.shortcut.Shortcut;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

/** A character played from login to logout: no path runs a statement on the world loop. */
class CharacterLoopJdbcTest extends CharacterLoopFixture {
    private static final String QUEST = "Q00999_Progress";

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
