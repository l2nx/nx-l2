/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static app.l2nx.highfive.mechanics.fishing.FishGroup.FISH_BOX;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.HS_FISH;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.SWIFT;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.UGLY;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.WIDE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.holders.SellBuffHolder;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.holders.player.SubClassHolder;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.FollowedLink;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.fishing.Fish;
import app.l2nx.highfive.mechanics.fishing.FishGroup;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestTimer;
import app.l2nx.highfive.mechanics.script.timers.TimerExecutor;
import app.l2nx.highfive.mechanics.script.timers.TimerHolder;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.holders.TradeList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import app.l2nx.highfive.taskmanagers.GameTimeTaskManager;
import it.unimi.dsi.fastutil.ints.Int2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

// A real Player needs the static data and the database; a mock running the real methods has its constructor and field
// initializers skipped, so each test installs the collections it reads.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerTest {
    private final Player player = mock(Player.class, CALLS_REAL_METHODS);

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<Player> call) {
            assertThatThrownBy(() -> call.accept(player))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<Player>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("load (static)", _ -> Player.load(null)),
                    Named.of("create (static)", _ -> Player.create(null, UUID.randomUUID(), "name", null)),
                    Named.of("getClient (accessor)", Player::getClient),
                    Named.of("isOnline (accessor)", Player::isOnline),
                    Named.of("setTeleMode (former public field)", p -> p.setTeleMode(1)),
                    Named.of("isPlayer", Player::isPlayer),
                    Named.of("sendPacket", p -> p.sendPacket(SystemMessageId.INCORRECT_ITEM_COUNT_2)),
                    Named.of("getPort", Player::getPort),
                    Named.of("addExpAndSp (former synchronized)", p -> p.addExpAndSp(1, 1)),
                    Named.of("getFriendList", Player::getFriendList),
                    Named.of("isFriend", p -> p.isFriend(1)),
                    Named.of("addFriend", p -> p.addFriend(1)),
                    Named.of("getSubClasses", Player::getSubClasses),
                    Named.of("getSubClass", p -> p.getSubClass(1)),
                    Named.of("getAutoSoulShot", Player::getAutoSoulShot),
                    Named.of("hasAutoSoulShot", p -> p.hasAutoSoulShot(1835)),
                    Named.of("getCubicIds", Player::getCubicIds),
                    Named.of("getSellingBuffs", Player::getSellingBuffs),
                    Named.of("getCharges", Player::getCharges));
        }

        @Test
        void isPlayer_shouldAnswer_whenCalledOnTheLoop() {
            final boolean actual = WorldLoopExtension.callInPass(player::isPlayer);

            assertThat(actual).isTrue();
        }
    }

    @Nested
    class FriendList {
        @Test
        void getFriendList_shouldBeAReadOnlySnapshotInAddingOrder() {
            install("friendList", new IntLinkedOpenHashSet());

            final Set<Integer> actual = WorldLoopExtension.callInPass(() -> {
                player.addFriend(30);
                player.addFriend(10);
                player.addFriend(20);
                final Set<Integer> snapshot = player.getFriendList();
                player.removeFriend(10);
                return snapshot;
            });

            assertThat(actual).containsExactly(30, 10, 20);
            assertThatThrownBy(() -> actual.add(40)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void isFriend_shouldAnswerFromTheLiveList() {
            install("friendList", new IntLinkedOpenHashSet());

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                player.addFriend(7);
                final boolean added = player.isFriend(7);
                player.removeFriend(7);
                return List.of(added, player.isFriend(7));
            });

            assertThat(actual).containsExactly(true, false);
        }
    }

    @Nested
    @ExtendWith(ClockBridgeExtension.class)
    @ResourceLock(ClockBridgeExtension.LOCK)
    class ActiveRequester {
        private final Player requester = mock(Player.class, CALLS_REAL_METHODS);

        @Test
        void getActiveRequester_shouldKeepTheRequester_whileItIsOnlineAndTheRequestRuns() {
            final Player actual = WorldLoopExtension.callInPass(() -> {
                requester.setOnlineStatus(true, false);
                requester.onTransactionRequest(player, RequestKind.FRIEND);
                return player.getActiveRequester();
            });

            assertThat(actual).isSameAs(requester);
        }

        @Test
        void getActiveRequester_shouldAnswerForTheKindThatWasAskedOnly() {
            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                requester.setOnlineStatus(true, false);
                requester.onTransactionRequest(player, RequestKind.FRIEND);
                return Arrays.asList(
                        player.getActiveRequester(RequestKind.FRIEND), player.getActiveRequester(RequestKind.EXCHANGE));
            });

            assertThat(actual).containsExactly(requester, null);
        }

        @Test
        void getActiveRequester_shouldForgetTheRequester_whenItLeftTheWorld() {
            final Player actual = WorldLoopExtension.callInPass(() -> {
                requester.setOnlineStatus(true, false);
                requester.onTransactionRequest(player, RequestKind.FRIEND);
                requester.setOnlineStatus(false, false);
                return player.getActiveRequester();
            });

            assertThat(actual).isNull();
        }
    }

    @Nested
    class AutoSoulShots {
        @Test
        void getAutoSoulShot_shouldBeAReadOnlySnapshot() {
            install("autoSoulShot", new IntLinkedOpenHashSet());

            final Set<Integer> actual = WorldLoopExtension.callInPass(() -> {
                player.addAutoSoulShot(1835);
                final Set<Integer> snapshot = player.getAutoSoulShot();
                player.removeAutoSoulShot(1835);
                return snapshot;
            });

            assertThat(actual).containsExactly(1835);
            assertThatThrownBy(() -> actual.add(2509)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void hasAutoSoulShot_shouldAnswerFromTheLiveSet() {
            install("autoSoulShot", new IntLinkedOpenHashSet());

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final boolean before = player.hasAutoSoulShots();
                player.addAutoSoulShot(1835);
                return List.of(before, player.hasAutoSoulShots(), player.hasAutoSoulShot(1835));
            });

            assertThat(actual).containsExactly(false, true, true);
        }
    }

    @Nested
    class ChargeAutoShots {
        @Test
        void chargeAutoShots_shouldUseOnlyTheShotsOfTheGivenActions() {
            install("autoSoulShot", new IntLinkedOpenHashSet());
            final PlayerInventory inventory = mock(PlayerInventory.class);
            install("inventory", inventory);
            final Item soulshot = shot(ActionType.SOULSHOT);
            final Item spiritshot = shot(ActionType.SPIRITSHOT);
            final Item summonSoulshot = shot(ActionType.SUMMON_SOULSHOT);
            when(inventory.getItemByItemId(1835)).thenReturn(soulshot);
            when(inventory.getItemByItemId(2509)).thenReturn(spiritshot);
            when(inventory.getItemByItemId(6645)).thenReturn(summonSoulshot);
            final RecordingShotHandler handler = new RecordingShotHandler();
            WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().registerHandler(handler));

            try {
                WorldLoopExtension.runInPass(() -> {
                    player.addAutoSoulShot(1835);
                    player.addAutoSoulShot(2509);
                    player.addAutoSoulShot(6645);
                    player.chargeAutoShots(ActionType.SOULSHOT, null);
                });
            } finally {
                WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().removeHandler(handler));
            }

            assertThat(handler.used).containsExactly(soulshot);
        }

        @Test
        void chargeAutoShots_shouldUseNoShot_whenTheKindOfItsActionIsNotCharged() {
            install("autoSoulShot", new IntLinkedOpenHashSet());
            final PlayerInventory inventory = mock(PlayerInventory.class);
            install("inventory", inventory);
            // No default action stubbed, so a null kind would match it if null were compared as a kind.
            final Item withoutAction = shot(null);
            when(inventory.getItemByItemId(1835)).thenReturn(withoutAction);
            final RecordingShotHandler handler = new RecordingShotHandler();
            WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().registerHandler(handler));

            try {
                WorldLoopExtension.runInPass(() -> {
                    player.addAutoSoulShot(1835);
                    player.chargeAutoShots(null, null);
                });
            } finally {
                WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().removeHandler(handler));
            }

            assertThat(handler.used).isEmpty();
        }

        @Test
        void chargeAutoShots_shouldDropAShot_whenItIsNoLongerInTheInventory() {
            install("autoSoulShot", new IntLinkedOpenHashSet());
            install("inventory", mock(PlayerInventory.class));

            final Set<Integer> actual = WorldLoopExtension.callInPass(() -> {
                player.addAutoSoulShot(1835);
                player.chargeAutoShots(ActionType.SOULSHOT, ActionType.SPIRITSHOT);
                return player.getAutoSoulShot();
            });

            assertThat(actual).isEmpty();
        }

        @Test
        void chargeAutoShots_shouldKeepAShotAndUseNone_whenItsStackIsPending() {
            install("autoSoulShot", new IntLinkedOpenHashSet());
            final PlayerInventory inventory = mock(PlayerInventory.class);
            install("inventory", inventory);
            final Item soulshot = shot(ActionType.SOULSHOT);
            when(inventory.getItemByItemIdIncludingPending(1835)).thenReturn(soulshot);
            final RecordingShotHandler handler = new RecordingShotHandler();
            WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().registerHandler(handler));

            final Set<Integer> actual;
            try {
                actual = WorldLoopExtension.callInPass(() -> {
                    player.addAutoSoulShot(1835);
                    player.chargeAutoShots(ActionType.SOULSHOT, null);
                    return player.getAutoSoulShot();
                });
            } finally {
                WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().removeHandler(handler));
            }

            assertThat(actual).containsExactly(1835);
            assertThat(handler.used).isEmpty();
        }

        private static Item shot(ActionType action) {
            final EtcItem template = mock(EtcItem.class);
            when(template.getDefaultAction()).thenReturn(action);
            when(template.getHandlerName()).thenReturn(RecordingShotHandler.class.getSimpleName());
            final Item item = mock(Item.class);
            when(item.getTemplate()).thenReturn(template);
            when(item.getEtcItem()).thenReturn(template);
            return item;
        }
    }

    @Nested
    class AddAdena {
        @Test
        void addAdena_shouldAddNothing_whenAPendingStackHoldsTheLimit() {
            final PlayerInventory inventory = mock(PlayerInventory.class);
            install("inventory", inventory);
            final long maxAdena = PlayerConfig.MAX_ADENA;
            PlayerConfig.MAX_ADENA = 1_000;
            when(inventory.getAdenaIncludingPending()).thenReturn(1_000L);

            try {
                WorldLoopExtension.runInPass(() -> player.addAdena(ItemProcessType.SELL, 50, null, false));
            } finally {
                PlayerConfig.MAX_ADENA = maxAdena;
            }

            verify(inventory, never()).addAdena(any(), anyLong(), any(), any());
        }
    }

    @Nested
    class DisableAutoShots {
        @Test
        void disableAutoShots_shouldOfferEveryShotInAddingOrder() {
            install("autoSoulShot", new IntLinkedOpenHashSet());
            final List<Integer> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                player.addAutoSoulShot(2509);
                player.addAutoSoulShot(1835);
                player.disableAutoShots(itemId -> {
                    actual.add(itemId);
                    return false;
                });
            });

            assertThat(actual).containsExactly(2509, 1835);
        }

        @Test
        void disableAutoShots_shouldKeepTheShots_whenTheFilterRejectsThem() {
            install("autoSoulShot", new IntLinkedOpenHashSet());

            final Set<Integer> actual = WorldLoopExtension.callInPass(() -> {
                player.addAutoSoulShot(2509);
                player.addAutoSoulShot(1835);
                player.disableAutoShots(itemId -> false);
                return player.getAutoSoulShot();
            });

            assertThat(actual).containsExactly(2509, 1835);
        }
    }

    @Nested
    class ProcessScriptEvent {
        @Test
        void processScriptEvent_shouldRunWithTheNpcWhosePageOfferedIt_whenThePlayerTurnedToAnotherSince() {
            final Npc offered = mock(Npc.class);
            final Npc clicked = mock(Npc.class);
            when(clicked.getObjectId()).thenReturn(268_439_010);
            final Quest script = mock(Quest.class);
            final ScriptManager scripts = mock(ScriptManager.class);
            when(scripts.getScript("Birthday")).thenReturn(script);
            doReturn(true).when(player).isInsideRadius2D(any(), anyInt());

            try (MockedStatic<ScriptManager> instance = mockStatic(ScriptManager.class)) {
                instance.when(ScriptManager::getInstance).thenReturn(scripts);
                WorldLoopExtension.runInPass(() -> {
                    World.addObject(clicked);
                    try {
                        Talks.turnTo(player, clicked);
                        player.processScriptEvent("Birthday", "despawn_npc", offered);
                    } finally {
                        World.removeObject(clicked);
                    }
                });
            }

            verify(script).notifyEvent("despawn_npc", offered, player);
            verifyNoMoreInteractions(script);
        }
    }

    @Nested
    class SetAccessLevel {
        private final AccessLevel previous = mock(AccessLevel.class);

        @BeforeEach
        void enterTheWorld() {
            install("accessLevel", previous);
            install("enteredWorld", true);
            install("appearance", mock(PlayerAppearance.class));
            doNothing().when(player).broadcastUserInfo();
        }

        @ParameterizedTest(name = "{0} to {1}")
        @CsvSource({"true, false, 1", "true, true, 1", "false, true, 1", "false, false, 0"})
        void setAccessLevel_shouldReviewTheStatesOfAGameMaster_beforeAndAfter(boolean was, boolean is, int reviews) {
            when(previous.isGm()).thenReturn(was);
            final AccessLevel next = mock(AccessLevel.class);
            when(next.isGm()).thenReturn(is);
            final AdminData levels = mock(AdminData.class);
            when(levels.getAccessLevel(50)).thenReturn(next);

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<AdminData> data = mockStatic(AdminData.class);
                        MockedStatic<World> world = mockStatic(World.class);
                        MockedStatic<CharInfoTable> names = mockStatic(CharInfoTable.class);
                        MockedStatic<GameMasterStates> states = mockStatic(GameMasterStates.class)) {
                    data.when(AdminData::getInstance).thenReturn(levels);
                    names.when(CharInfoTable::getInstance).thenReturn(mock(CharInfoTable.class));

                    player.setAccessLevel(50);

                    states.verify(() -> GameMasterStates.rightsChanged(player), times(reviews));
                }
            });
        }
    }

    @Nested
    class StartTrade {
        @Test
        void startTrade_shouldLeaveTheOpenTradeAlone_whenThePartnerAlreadyTrades() {
            final Player victim = mock(Player.class, CALLS_REAL_METHODS);
            final Player accomplice = mock(Player.class, CALLS_REAL_METHODS);
            doNothing().when(player).onTradeStart(any());
            doNothing().when(accomplice).onTradeStart(any());

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final TradeList open = new TradeList(player);
                open.setPartner(victim);
                player.setActiveTradeList(open);
                return List.of(
                        player.startTrade(accomplice),
                        accomplice.startTrade(player),
                        player.getActiveTradeList() == open);
            });

            assertThat(actual).containsExactly(false, false, true);
        }
    }

    @Nested
    class HtmlDialogs {
        private final ClientPort port = mock(ClientPort.class);

        @BeforeEach
        void openWindows() {
            doReturn(port).when(player).getPort();
        }

        @Test
        void showHtml_shouldAllowTheActionsOfTheDialog_beforeItOpens() {
            final HtmlDialog dialog = new HtmlDialog(7, "<a action=\"bypass -h buy 1\">Buy</a>");
            final List<FollowedLink> offeredAtOpening = new ArrayList<>();
            doAnswer(_ -> offeredAtOpening.add(DialogWindows.follow(player, "buy 1")))
                    .when(port)
                    .emit(dialog.shown());

            WorldLoopExtension.runInPass(() -> DialogWindows.show(player, dialog));

            assertThat(offeredAtOpening)
                    .singleElement()
                    .extracting(FollowedLink::npcHandle)
                    .isEqualTo(7);
        }

        @Test
        void showHtml_shouldDropTheActionsOfTheDialogItReplaces() {
            final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
                DialogWindows.show(player, new HtmlDialog("<a action=\"bypass -h buy 1\">Buy</a>"));
                DialogWindows.show(player, new HtmlDialog("nothing to click"));
                return DialogWindows.follow(player, "buy 1");
            });

            assertThat(actual).isNull();
        }

        @Test
        void showHtml_shouldAllowNoAction_whenTheDialogRefusesThem() {
            final HtmlDialog dialog = new HtmlDialog("<a action=\"bypass -h buy 1\">Buy</a>");
            dialog.refuseActions();

            final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
                DialogWindows.show(player, dialog);
                return DialogWindows.follow(player, "buy 1");
            });

            assertThat(actual).isNull();
            verify(port).emit(dialog.shown());
        }

        @Test
        void showHtml_shouldSkipALinkItRefuses_andAllowTheNext() {
            final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
                DialogWindows.show(
                        player,
                        new HtmlDialog(
                                "<a action=\"link \">x</a><a action=\"link ../up.htm\">x</a><a action=\"link ok.htm\">x</a>"));
                return DialogWindows.follow(player, "link ok.htm");
            });

            assertThat(actual).isNotNull();
        }

        @Test
        void closeTutorialHtml_shouldDropItsActionsAndCloseTheWindow() {
            final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
                DialogWindows.show(player, HtmlDialog.tutorial("<a action=\"link tutorial_close\">Close</a>"));
                DialogWindows.closeTutorial(player);
                return DialogWindows.follow(player, "link tutorial_close");
            });

            assertThat(actual).isNull();
            verify(port).emit(TutorialClosed.INSTANCE);
        }
    }

    @Nested
    class SendItemListNow {
        @Test
        void sendItemListNow_shouldSendTheQuestItemsAfterTheItemList() {
            install("inventory", mock(PlayerInventory.class));
            final List<String> sent = new ArrayList<>();
            doAnswer(call -> sent.add(call.getArgument(0).getClass().getSimpleName()))
                    .when(player)
                    .sendPacket(any(ServerPacket.class));

            WorldLoopExtension.runInPass(() -> player.sendItemListNow(true));

            assertThat(sent).containsExactly("ItemList", "ExQuestItemList");
        }
    }

    @Nested
    class SubClasses {
        private MockedStatic<ExperienceData> experience;

        @BeforeEach
        void bindExperience() {
            experience = mockStatic(ExperienceData.class);
            experience.when(ExperienceData::getInstance).thenReturn(mock(ExperienceData.class));
        }

        @AfterEach
        void releaseExperience() {
            experience.close();
        }

        @Test
        void getSubClasses_shouldBeAReadOnlySnapshotByClassIndex() {
            final Int2ObjectRBTreeMap<SubClassHolder> subClasses = new Int2ObjectRBTreeMap<>();
            install("subClasses", subClasses);

            final Map<Integer, SubClassHolder> actual = WorldLoopExtension.callInPass(() -> {
                subClasses.put(3, new SubClassHolder());
                subClasses.put(1, new SubClassHolder());
                subClasses.put(2, new SubClassHolder());
                return player.getSubClasses();
            });

            assertThat(actual.keySet()).containsExactly(1, 2, 3);
            assertThatThrownBy(() -> actual.remove(1)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void getSubClass_shouldBeTheHolderOfTheClassIndex() {
            final Int2ObjectRBTreeMap<SubClassHolder> subClasses = new Int2ObjectRBTreeMap<>();
            install("subClasses", subClasses);
            final SubClassHolder expected = WorldLoopExtension.callInPass(SubClassHolder::new);
            subClasses.put(2, expected);

            final SubClassHolder actual = WorldLoopExtension.callInPass(() -> player.getSubClass(2));

            assertThat(actual).isSameAs(expected);
        }
    }

    @Nested
    @ExtendWith(ClockBridgeExtension.class)
    @ResourceLock(ClockBridgeExtension.LOCK)
    class RemoveWaitingSkillSaves {
        @Test
        void removeWaitingSkillSaves_shouldDropTheSkillFromTheSavesOfEveryClass() {
            final CharacterSkillSave kept = reuse(1, 1324);
            final Map<Integer, List<CharacterSkillSave>> saves = new HashMap<>();
            saves.put(0, List.of(reuse(0, 2510)));
            saves.put(1, List.of(reuse(1, 2510), kept));
            install("classSkillSaves", saves);

            final List<CharacterSkillSave> actual = WorldLoopExtension.callInPass(() -> {
                player.removeWaitingSkillSaves(2510);
                return player.skillSaveRows();
            });

            assertThat(actual).containsExactly(kept);
        }

        private static CharacterSkillSave reuse(int classIndex, int skillId) {
            return CharacterSkillSave.builder()
                    .id(new CharacterSkillSave.Key(UUID.randomUUID(), classIndex, skillId, 1))
                    .restoreType(SkillRestoreType.REUSE)
                    .reuseDelayMs(86_400_000)
                    .buffOrder(1)
                    .build();
        }
    }

    @Nested
    class SellingBuffs {
        @Test
        void getSellingBuffs_shouldBeAReadOnlySnapshot() {
            install("sellBuffs", new ObjectArrayList<SellBuffHolder>());
            final SellBuffHolder holder = new SellBuffHolder(1204, 5000);

            final List<SellBuffHolder> actual = WorldLoopExtension.callInPass(() -> {
                player.addSellingBuff(holder);
                final List<SellBuffHolder> snapshot = player.getSellingBuffs();
                player.removeSellingBuff(holder);
                return snapshot;
            });

            assertThat(actual).containsExactly(holder);
            assertThatThrownBy(() -> actual.add(holder)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void getSellingBuff_shouldFindTheHolderBySkillId() {
            install("sellBuffs", new ObjectArrayList<SellBuffHolder>());
            final SellBuffHolder expected = new SellBuffHolder(1204, 5000);

            final List<SellBuffHolder> actual = WorldLoopExtension.callInPass(() -> {
                player.addSellingBuff(new SellBuffHolder(1040, 100));
                player.addSellingBuff(expected);
                return Arrays.asList(player.getSellingBuff(1204), player.getSellingBuff(1068));
            });

            assertThat(actual).containsExactly(expected, null);
        }
    }

    @Nested
    class CheckAndEquipAmmunition {
        @ParameterizedTest(name = "{0}, pending {1}")
        @MethodSource("cases")
        void checkAndEquip_shouldAllowTheShotOnlyFromALiveStack(
                Predicate<Player> checkAndEquip, boolean pending, boolean expected) {
            final PlayerInventory inventory = mock(PlayerInventory.class);
            install("inventory", inventory);
            final Item ammunition = mock(Item.class);
            when(ammunition.isPending()).thenReturn(pending);
            when(inventory.getPaperdollItem(Inventory.PAPERDOLL_LHAND)).thenReturn(ammunition);

            final boolean actual = WorldLoopExtension.callInPass(() -> checkAndEquip.test(player));

            assertThat(actual).isEqualTo(expected);
        }

        static Stream<Arguments> cases() {
            final Named<Predicate<Player>> arrows = Named.of("arrows", Player::checkAndEquipArrows);
            final Named<Predicate<Player>> bolts = Named.of("bolts", Player::checkAndEquipBolts);
            return Stream.of(
                    Arguments.of(arrows, true, false),
                    Arguments.of(arrows, false, true),
                    Arguments.of(bolts, true, false),
                    Arguments.of(bolts, false, true));
        }
    }

    @Nested
    class UpdateAndBroadcastStatus {
        @Test
        void updateAndBroadcastStatus_shouldShowThePlayerOnce_andRefreshThePenaltiesLater() {
            doNothing().when(player).broadcastUserInfo();
            doNothing().when(player).refreshOverloaded();
            doNothing().when(player).refreshExpertisePenalty();

            WorldLoopExtension.runInPass(player::updateAndBroadcastStatus);
            verify(player).broadcastUserInfo();
            verify(player, never()).refreshOverloaded();
            WorldLoopExtension.passAfter(Duration.ofMillis(50));

            verify(player).broadcastUserInfo();
            verify(player).refreshOverloaded();
            verify(player).refreshExpertisePenalty();
        }
    }

    @Nested
    class StopAllTasks {
        @Test
        void stopAllTasks_shouldRemoveTheTimerFromItsScript_whenThePlayerLeaves() {
            install("questTimers", new ArrayList<QuestTimer>());
            install("timerHolders", new ArrayList<TimerHolder<?>>());

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final TimerExecutor<String> timers = new TimerExecutor<>(_ -> {}, _ -> {});
                timers.addTimer("REWARD", 60_000, null, player);
                player.stopAllTasks();
                return timers.hasTimer("REWARD", null, player);
            });

            assertThat(actual).isFalse();
        }
    }

    @Nested
    @ExtendWith(ClockBridgeExtension.class)
    @ResourceLock(ClockBridgeExtension.LOCK)
    class StartLookingForFishTask {
        private static final int GUTS_CHECK_TIME = 5;

        @ParameterizedTest(name = "multiplier {0}")
        @CsvSource({"133, 665", "100, 500", "66, 330"})
        void startLookingForFishTask_shouldCheckForABiteEveryGutsCheckPeriodOfTheLure(int multiplier, long expected) {
            final Fish fish = mock(Fish.class);
            when(fish.getGutsCheckTime()).thenReturn(GUTS_CHECK_TIME);
            when(fish.getFishGrade()).thenReturn(1);
            when(fish.getFishGroup()).thenReturn(FishGroup.SWIFT);
            when(fish.getStartCombatTime()).thenReturn(60);
            install("fish", fish);
            final EtcItem template = mock(EtcItem.class);
            when(template.getGutsCheckMultiplier()).thenReturn(multiplier);
            final Item lure = mock(Item.class);
            when(lure.getEtcItem()).thenReturn(template);
            when(lure.getTemplate()).thenReturn(template);
            install("lure", lure);

            WorldLoopExtension.runInPass(player::startLookingForFishTask);
            // The first check runs after 10 s; from then on the delay to the next one is the period.
            WorldLoopExtension.passAfter(Duration.ofSeconds(10));

            final ScheduledFuture<?> task = read("taskForFish");
            assertThat((Future<?>) task).as("bite-check task").isNotNull();
            assertThat(task.getDelay(TimeUnit.MILLISECONDS)).isEqualTo(expected);
        }
    }

    @Nested
    @ExtendWith(ClockBridgeExtension.class)
    @ResourceLock(ClockBridgeExtension.LOCK)
    class StartFishing {
        // A cast of a player with Fishing Expertise 27 is for a fish of level 26 or 27, without it for one of level 1.
        private static final int MASTER = 27;
        private static final int NOVICE = 0;

        @ParameterizedTest(name = "roll {0} -> {1}")
        @CsvSource({
            "0, SWIFT",
            "54, SWIFT",
            "55, UGLY",
            "74, UGLY",
            "75, WIDE",
            "94, WIDE",
            "95, FISH_BOX",
            "99, FISH_BOX"
        })
        void startFishing_shouldPickTheGroupByWeight(int roll, FishGroup expected) {
            final Item lure = lure(false, Map.of(SWIFT, 55, WIDE, 20, UGLY, 20, FISH_BOX, 5));
            final RandomGenerator random = mock(RandomGenerator.class);
            when(random.nextInt(100)).thenReturn(roll);

            final FishGroup actual;
            try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                clock.when(ClockBridge::random).thenReturn(random);
                actual = cast(lure, NOVICE, false, false);
            }

            assertThat(actual).isEqualTo(expected);
        }

        @ParameterizedTest(name = "expertise {0}, Hot Springs {1} -> {2}")
        @CsvSource({"27, true, HS_FISH", "27, false, NONE", "0, true, NONE"})
        void startFishing_shouldCatchTheHotSpringsFishOnlyInTheHotSpringsAtItsLevel(
                int expertise, boolean hotSprings, FishGroup expected) {
            final Item lure = lure(false, Map.of(HS_FISH, 100));

            final FishGroup actual = cast(lure, expertise, hotSprings, false);

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void startFishing_shouldCatchTheHotSpringsFish_whenTheRollFallsBelowItsFirstLevel() {
            final Item lure = lure(false, Map.of(HS_FISH, 100));
            final RandomGenerator random = mock(RandomGenerator.class);
            // 60 of 100 is one level below the angler's.
            when(random.nextInt(100)).thenReturn(60);

            final FishGroup actual;
            try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                clock.when(ClockBridge::random).thenReturn(random);
                actual = cast(lure, 20, true, false);
            }

            assertThat(actual).isEqualTo(HS_FISH);
        }

        @Test
        void startFishing_shouldCatchAnotherGroupOfTheLure_whenTheHotSpringsFishIsOutOfReach() {
            final Item lure = lure(false, Map.of(HS_FISH, 100_000, SWIFT, 1));

            final FishGroup actual = cast(lure, MASTER, false, false);

            assertThat(actual).isEqualTo(SWIFT);
        }

        @ParameterizedTest(name = "night lure {0}, night {1} -> {2}")
        @CsvSource({"true, true, SWIFT", "true, false, NONE", "false, true, NONE", "false, false, SWIFT"})
        void startFishing_shouldBiteOnlyAtTheTimeOfTheLure(boolean nightLure, boolean night, FishGroup expected) {
            final Item lure = lure(nightLure, Map.of(SWIFT, 1));

            final FishGroup actual = cast(lure, NOVICE, false, night);

            assertThat(actual).isEqualTo(expected);
        }

        private static Item lure(boolean nightLure, Map<FishGroup, Integer> fishGroups) {
            final EtcItem template = mock(EtcItem.class);
            when(template.isNightLure()).thenReturn(nightLure);
            when(template.getFishGroups()).thenReturn(fishGroups);
            final Item lure = mock(Item.class);
            when(lure.getEtcItem()).thenReturn(template);
            return lure;
        }

        private FishGroup cast(Item lure, int expertise, boolean hotSprings, boolean night) {
            install("lure", lure);
            final EffectList effects = mock(EffectList.class);
            final GameTimeTaskManager time = mock(GameTimeTaskManager.class);
            WorldLoopExtension.runInPass(() -> {
                doNothing().when(player).stopMove(null);
                doNothing().when(player).setImmobilized(true);
                doNothing().when(player).sendPacket(any(SystemMessageId.class));
                doNothing().when(player).sendPacket(any(ServerPacket.class));
                doNothing().when(player).broadcastPacket(any(ServerPacket.class));
                doNothing().when(player).startLookingForFishTask();
                doReturn(effects).when(player).getEffectList();
                doReturn(expertise).when(player).getSkillLevel(1315);
                when(time.isNight()).thenReturn(night);
                try (MockedStatic<GameTimeTaskManager> bridge = mockStatic(GameTimeTaskManager.class)) {
                    bridge.when(GameTimeTaskManager::getInstance).thenReturn(time);
                    player.startFishing(0, 0, 0, hotSprings);
                }
            });

            final Fish fish = read("fish");
            return fish.getFishGroup();
        }
    }

    private static final class RecordingShotHandler implements IItemHandler {
        private final List<Item> used = new ArrayList<>();

        @Override
        public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
            used.add(item);
            return true;
        }
    }

    private void install(String name, Object value) {
        try {
            final Field field = Player.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(player, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T read(String name) {
        try {
            final Field field = Player.class.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(player);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
