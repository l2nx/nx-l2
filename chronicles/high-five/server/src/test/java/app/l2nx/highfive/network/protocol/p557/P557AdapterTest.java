/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.mail.ItemCount;
import app.l2nx.engine.mail.command.CancelMail;
import app.l2nx.engine.mail.command.DeleteReceivedMail;
import app.l2nx.engine.mail.command.DeleteSentMail;
import app.l2nx.engine.mail.command.ListMailableItems;
import app.l2nx.engine.mail.command.ListReceivedMail;
import app.l2nx.engine.mail.command.ListSentMail;
import app.l2nx.engine.mail.command.OpenReceivedMail;
import app.l2nx.engine.mail.command.OpenSentMail;
import app.l2nx.engine.mail.command.ReceiveAttachments;
import app.l2nx.engine.mail.command.ReturnMail;
import app.l2nx.engine.mail.command.SendMail;
import app.l2nx.engine.mail.view.MailBox;
import app.l2nx.highfive.action.command.ClearTarget;
import app.l2nx.highfive.action.command.ClickObject;
import app.l2nx.highfive.action.command.SelectTarget;
import app.l2nx.highfive.character.command.CheckCharacterName;
import app.l2nx.highfive.character.command.CreateCharacter;
import app.l2nx.highfive.character.command.DeleteCharacter;
import app.l2nx.highfive.character.command.EnterWorld;
import app.l2nx.highfive.character.command.ListCharacters;
import app.l2nx.highfive.character.command.ListStartingClasses;
import app.l2nx.highfive.character.command.Logout;
import app.l2nx.highfive.character.command.Restart;
import app.l2nx.highfive.character.command.RestoreCharacter;
import app.l2nx.highfive.character.command.SelectCharacter;
import app.l2nx.highfive.character.command.UseAction;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.command.RunUserCommand;
import app.l2nx.highfive.chat.command.SendChat;
import app.l2nx.highfive.chat.command.StopSnooping;
import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.command.AttackTarget;
import app.l2nx.highfive.combat.command.ReturnToRestartPoint;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.command.ListCursedWeapons;
import app.l2nx.highfive.cursedweapon.command.LocateCursedWeapons;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.exchange.command.AnswerExchange;
import app.l2nx.highfive.exchange.command.AskForExchange;
import app.l2nx.highfive.exchange.command.ConfirmExchange;
import app.l2nx.highfive.exchange.command.OfferItem;
import app.l2nx.highfive.html.command.FollowLink;
import app.l2nx.highfive.html.command.FollowTutorialLink;
import app.l2nx.highfive.inventory.command.ArrangeInventory;
import app.l2nx.highfive.inventory.command.ArrangeInventory.Place;
import app.l2nx.highfive.inventory.command.DestroyItem;
import app.l2nx.highfive.inventory.command.DropItem;
import app.l2nx.highfive.inventory.command.ShowInventory;
import app.l2nx.highfive.inventory.command.ShowLinkedItem;
import app.l2nx.highfive.inventory.command.SwitchAutoShots;
import app.l2nx.highfive.inventory.command.TakeOffItem;
import app.l2nx.highfive.inventory.command.UseItem;
import app.l2nx.highfive.item.InventorySettings;
import app.l2nx.highfive.login.command.Authenticate;
import app.l2nx.highfive.manor.command.ListManorCastles;
import app.l2nx.highfive.movement.MoveInput;
import app.l2nx.highfive.movement.command.CompleteTeleport;
import app.l2nx.highfive.movement.command.EndTurn;
import app.l2nx.highfive.movement.command.MoveBlocked;
import app.l2nx.highfive.movement.command.MoveTo;
import app.l2nx.highfive.movement.command.ReportPosition;
import app.l2nx.highfive.movement.command.StartTurn;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.OpcodeTable;
import app.l2nx.highfive.network.protocol.mail.MailNumbers;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Mappers;
import app.l2nx.highfive.pet.command.OrderSummon;
import app.l2nx.highfive.quest.command.AbandonQuest;
import app.l2nx.highfive.quest.command.ShowQuestLog;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.command.CraftItem;
import app.l2nx.highfive.recipe.command.ForgetRecipe;
import app.l2nx.highfive.recipe.command.OpenRecipeBook;
import app.l2nx.highfive.recipe.command.OpenWorkshop;
import app.l2nx.highfive.recipe.command.OrderCraft;
import app.l2nx.highfive.recipe.command.SetWorkshopTitle;
import app.l2nx.highfive.recipe.command.ShowCraft;
import app.l2nx.highfive.recipe.command.ShowWorkshop;
import app.l2nx.highfive.recipe.command.ShowWorkshopCraft;
import app.l2nx.highfive.reflection.command.ShowReentryLocks;
import app.l2nx.highfive.residence.command.ShowCastles;
import app.l2nx.highfive.residence.command.ShowClanHalls;
import app.l2nx.highfive.residence.command.ShowFortressMap;
import app.l2nx.highfive.residence.command.ShowFortresses;
import app.l2nx.highfive.residence.command.ShowSeeds;
import app.l2nx.highfive.sevensigns.command.OpenMap;
import app.l2nx.highfive.shop.command.BuyFromShop;
import app.l2nx.highfive.shop.command.ExchangeByList;
import app.l2nx.highfive.shop.command.SellToShop;
import app.l2nx.highfive.shop.command.TakeRefund;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.MacroType;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.command.DeleteMacro;
import app.l2nx.highfive.shortcut.command.LoadKeyMapping;
import app.l2nx.highfive.shortcut.command.PlaceShortcut;
import app.l2nx.highfive.shortcut.command.RemoveShortcut;
import app.l2nx.highfive.shortcut.command.SaveKeyMapping;
import app.l2nx.highfive.shortcut.command.SaveMacro;
import app.l2nx.highfive.skill.CastPoint;
import app.l2nx.highfive.skill.command.DispelAbnormal;
import app.l2nx.highfive.skill.command.ShowCooldowns;
import app.l2nx.highfive.skill.command.ShowSkills;
import app.l2nx.highfive.skill.command.UseSkill;
import app.l2nx.highfive.trade.command.BuyFromStore;
import app.l2nx.highfive.trade.command.CloseStore;
import app.l2nx.highfive.trade.command.OpenBuyStore;
import app.l2nx.highfive.trade.command.OpenSellStore;
import app.l2nx.highfive.trade.command.SellToStore;
import app.l2nx.highfive.trade.command.WriteSign;
import app.l2nx.highfive.vehicle.Steering;
import app.l2nx.highfive.vehicle.command.BoardBoat;
import app.l2nx.highfive.vehicle.command.LeaveBoat;
import app.l2nx.highfive.vehicle.command.SteerAirship;
import app.l2nx.highfive.vehicle.command.StopOnBoat;
import app.l2nx.highfive.vehicle.command.UseAirshipAction;
import app.l2nx.highfive.vehicle.command.WalkOnAirship;
import app.l2nx.highfive.vehicle.command.WalkOnBoat;
import app.l2nx.highfive.vitality.command.Recommend;
import app.l2nx.highfive.warehouse.ItemAmount;
import app.l2nx.highfive.warehouse.command.DepositItems;
import app.l2nx.highfive.warehouse.command.WithdrawItems;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import app.l2nx.protocol.game.p557.clientpackets.CAction;
import app.l2nx.protocol.game.p557.clientpackets.CAppearing;
import app.l2nx.protocol.game.p557.clientpackets.CCharacterSelect;
import app.l2nx.protocol.game.p557.clientpackets.CEnterWorld;
import app.l2nx.protocol.game.p557.clientpackets.CExCancelSendPost;
import app.l2nx.protocol.game.p557.clientpackets.CExDeleteReceivedPost;
import app.l2nx.protocol.game.p557.clientpackets.CExDeleteSentPost;
import app.l2nx.protocol.game.p557.clientpackets.CExLoadUiSetting;
import app.l2nx.protocol.game.p557.clientpackets.CExReceivePost;
import app.l2nx.protocol.game.p557.clientpackets.CExRejectPost;
import app.l2nx.protocol.game.p557.clientpackets.CExReqManorList;
import app.l2nx.protocol.game.p557.clientpackets.CExRequestReceivedPost;
import app.l2nx.protocol.game.p557.clientpackets.CExRequestSentPostList;
import app.l2nx.protocol.game.p557.clientpackets.CExSendPost;
import app.l2nx.protocol.game.p557.clientpackets.CLogin;
import app.l2nx.protocol.game.p557.clientpackets.CLogout;
import app.l2nx.protocol.game.p557.clientpackets.CMultiSellChoose;
import app.l2nx.protocol.game.p557.clientpackets.CPassCmdToServer;
import app.l2nx.protocol.game.p557.clientpackets.CRequestSkillCoolTime;
import app.l2nx.protocol.game.p557.clientpackets.CRestartPoint;
import app.l2nx.protocol.game.p557.clientpackets.CTargetUnselected;
import app.l2nx.protocol.game.p557.clientpackets.CUseItem;
import app.l2nx.protocol.game.p557.clientpackets.CValidatePosition;
import app.l2nx.protocol.game.p557.wire.CBuyList;
import app.l2nx.protocol.game.p557.wire.CCanNotMoveAnymore;
import app.l2nx.protocol.game.p557.wire.CCharacterCreate;
import app.l2nx.protocol.game.p557.wire.CCharacterDelete;
import app.l2nx.protocol.game.p557.wire.CDelShortcut;
import app.l2nx.protocol.game.p557.wire.CDeleteMacro;
import app.l2nx.protocol.game.p557.wire.CDestroyItem;
import app.l2nx.protocol.game.p557.wire.CDestroyQuest;
import app.l2nx.protocol.game.p557.wire.CDropItem;
import app.l2nx.protocol.game.p557.wire.CExAutoSoulshot;
import app.l2nx.protocol.game.p557.wire.CExCharacterBack;
import app.l2nx.protocol.game.p557.wire.CExCheckCharName;
import app.l2nx.protocol.game.p557.wire.CExDispel;
import app.l2nx.protocol.game.p557.wire.CExMagicSkillUseGround;
import app.l2nx.protocol.game.p557.wire.CExRefundReq;
import app.l2nx.protocol.game.p557.wire.CExRequestPostItemList;
import app.l2nx.protocol.game.p557.wire.CExRequestReceivedPostList;
import app.l2nx.protocol.game.p557.wire.CExRequestSentPost;
import app.l2nx.protocol.game.p557.wire.CExRqItemLink;
import app.l2nx.protocol.game.p557.wire.CExSaveInventoryOrder;
import app.l2nx.protocol.game.p557.wire.CExSaveUiSetting;
import app.l2nx.protocol.game.p557.wire.CExShowFortressMapInfo;
import app.l2nx.protocol.game.p557.wire.CExTargetActionMenu;
import app.l2nx.protocol.game.p557.wire.CItemList;
import app.l2nx.protocol.game.p557.wire.CLinkHtml;
import app.l2nx.protocol.game.p557.wire.CMagicSkillUse;
import app.l2nx.protocol.game.p557.wire.CMakeMacro;
import app.l2nx.protocol.game.p557.wire.CMoveToLocation;
import app.l2nx.protocol.game.p557.wire.CNewCharacter;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreBuyBuyListSend;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreBuyListSend;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreBuyListSet;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreListSet;
import app.l2nx.protocol.game.p557.wire.CRestart;
import app.l2nx.protocol.game.p557.wire.CRestoreCharacter;
import app.l2nx.protocol.game.p557.wire.CSay2;
import app.l2nx.protocol.game.p557.wire.CSellList;
import app.l2nx.protocol.game.p557.wire.CShortcutReg;
import app.l2nx.protocol.game.p557.wire.CSnoopQuit;
import app.l2nx.protocol.game.p557.wire.CTradeAdd;
import app.l2nx.protocol.game.p557.wire.CTradeDone;
import app.l2nx.protocol.game.p557.wire.CTradeRequest;
import app.l2nx.protocol.game.p557.wire.CTradeStart;
import app.l2nx.protocol.game.p557.wire.CTutorialLinkHtml;
import app.l2nx.protocol.game.p557.wire.CTutorialPassCmdToServer;
import app.l2nx.protocol.game.p557.wire.CUnequipItem;
import app.l2nx.protocol.game.p557.wire.CWarehouseDepositList;
import app.l2nx.protocol.game.p557.wire.CWarehouseWithdrawList;
import app.l2nx.protocol.game.p557.wire.WarehouseItem;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.channel.embedded.EmbeddedChannel;
import java.net.Inet4Address;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.INVENTORY")
class P557AdapterTest {
    /** The mail of number 1 in {@link #connection}, whose box does not matter to a decoder. */
    private static final UUID MAIL = UUID.fromString("018f0000-0000-7000-8000-000000000001");

    private final P557Adapter adapter = new P557Adapter(new P557Mappers(List.of()));
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final EmbeddedChannel channel = new EmbeddedChannel();
    // Decoding only: the channel has no outbound queue.
    private final GameConnection connection = new GameConnection(
            channel, GameFrameCipher.server(), null, new NetworkMetrics(meters), NetworkProperties.defaults());

    private final ChangedSetting<InventorySettings> slots =
            ChangedSetting.of(GameSettings.INVENTORY, "slots.dwarf=10", "slots.others=10", "slots.game-master=10");

    @BeforeEach
    void setUp() {
        MailNumbers.of(connection).show(MailBox.RECEIVED, List.of(MAIL));
    }

    @AfterEach
    void tearDown() {
        slots.close();
        channel.finishAndReleaseAll();
    }

    static Stream<Arguments> actions() {
        return Stream.of(
                Arguments.of(22, OrderSummon.class),
                Arguments.of(1007, OrderSummon.class),
                Arguments.of(26, UseAction.class),
                Arguments.of(37, UseAction.class),
                Arguments.of(999999, UseAction.class),
                Arguments.of(67, UseAirshipAction.class));
    }

    @ParameterizedTest
    @ValueSource(ints = {0x53, 0x54, 0x75})
    void lookup_shouldCharge_whatEverybodyAroundABoatIsShown(int opcode) {
        assertThat(adapter.lookup(Unpooled.buffer().writeByte(opcode)).extraCost())
                .isEqualTo(1);
    }

    @ParameterizedTest(name = "{0} is {1}")
    @MethodSource("actions")
    void lookup_shouldTellAnOrderToASummonAndAButtonOfAnAirshipFromAnAction(int number, Class<?> command) {
        final ByteBuf frame = Unpooled.buffer()
                .writeByte(0x56)
                .writeIntLE(number)
                .writeIntLE(0)
                .writeByte(0);

        assertThat(adapter.lookup(frame).decoder().decode(frame, connection)).isInstanceOf(command);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(ints = {140, 267, 542, 556, 558, -2})
    void accepts_shouldTakeRevision557Only(int other) {
        assertThat(adapter.accepts(557)).isTrue();
        assertThat(adapter.accepts(other)).isFalse();
    }

    @Test
    void keyFrame_shouldHaveTheLengthAndFlagsOfOneAClientConfirms() {
        final byte[] key = HexFormat.of().parseHex("0102030405060708c8279301a16c3197");

        assertThat(payload(adapter.keyFrame(UnpooledByteBufAllocator.DEFAULT, key)))
                .hasSize(2 * 26)
                .startsWith("2e01" + "0102030405060708" + "01000000");
    }

    @Test
    void refusalFrame_shouldBeAVersionCheckWithoutAKey() {
        assertThat(payload(P557Adapter.refusalFrame(UnpooledByteBufAllocator.DEFAULT)))
                .isEqualTo("2e00");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("commands")
    void decode_shouldReadTheCommandOfAPacket(Object expected, Consumer<ByteBuf> packet) {
        final ByteBuf frame = Unpooled.buffer();
        packet.accept(frame);

        assertThat(adapter.lookup(frame).decoder().decode(frame, connection)).isEqualTo(expected);
    }

    static Stream<Arguments> commands() {
        return Stream.of(
                command(new SelectCharacter(2), new CCharacterSelect(2)::encode),
                command(new DeleteCharacter(1), new CCharacterDelete(1)::write),
                command(new RestoreCharacter(1), new CRestoreCharacter(1)::write),
                command(new ListStartingClasses(), CNewCharacter.INSTANCE::write),
                command(new CheckCharacterName("Alice"), new CExCheckCharName("Alice")::write),
                command(new ListCharacters(), CExCharacterBack.INSTANCE::write),
                command(Restart.INSTANCE, CRestart.INSTANCE::write),
                command(Logout.INSTANCE, CLogout.INSTANCE::encode),
                command(
                        new ClickObject(7, true),
                        CAction.builder().objectId(7).shiftPressed(true).build()::encode),
                command(
                        PlaceShortcut.builder()
                                .position(13)
                                .type(ShortcutType.SKILL)
                                .id(3)
                                .level(102)
                                .build(),
                        CShortcutReg.builder()
                                .kind(2)
                                .position(13)
                                .id(3)
                                .level(37)
                                .subLevel(1002)
                                .characterType(1)
                                .build()::write),
                command(new RemoveShortcut(13), new CDelShortcut(13)::write),
                command(ShowQuestLog.INSTANCE, out -> out.writeByte(0x62)),
                command(ShowCooldowns.INSTANCE, CRequestSkillCoolTime.INSTANCE::encode),
                command(ShowSkills.INSTANCE, out -> out.writeByte(0x50)),
                command(
                        new ShowReentryLocks(true),
                        out -> out.writeByte(0xD0).writeShortLE(0xBD).writeByte(1)),
                command(
                        new ShowReentryLocks(false),
                        out -> out.writeByte(0xD0).writeShortLE(0xBD).writeByte(0)),
                command(new UseSkill(370, null, true, false), new CMagicSkillUse(370, true, false)::write),
                command(
                        new UseSkill(370, new CastPoint(1, -2, 3), false, true),
                        new CExMagicSkillUseGround(1, -2, 3, 370, false, true)::write),
                command(new RunUserCommand(52), out -> out.writeByte(0xB3).writeIntLE(52)),
                command(
                        new StartTurn(100, -1),
                        out -> out.writeByte(0x5B).writeIntLE(100).writeIntLE(-1)),
                command(
                        new EndTurn(100),
                        out -> out.writeByte(0x5C).writeIntLE(100).writeIntLE(9)),
                command(
                        new Recommend(7),
                        out -> out.writeByte(0xD0).writeShortLE(0x7E).writeIntLE(7)),
                command(new OpenRecipeBook(true), out -> out.writeByte(0xB5).writeIntLE(0)),
                command(new ForgetRecipe(9), out -> out.writeByte(0xB6).writeIntLE(9)),
                command(new ShowCraft(9), out -> out.writeByte(0xB7).writeIntLE(9)),
                command(
                        new CraftItem(9, true),
                        out -> out.writeByte(0xB8).writeIntLE(9).writeZero(16)),
                command(new SetWorkshopTitle(null), out -> out.writeByte(0xBA).writeShortLE(0)),
                command(
                        new OpenWorkshop(List.of(new WorkshopOffer(9, 500))),
                        out -> out.writeByte(0xBB).writeIntLE(1).writeIntLE(9).writeLongLE(500)),
                command(new CloseStore(), out -> out.writeByte(0xBC)),
                command(new ShowWorkshop(7), out -> out.writeByte(0xC0).writeIntLE(7)),
                command(
                        new ShowWorkshopCraft(7, 9),
                        out -> out.writeByte(0xBE).writeIntLE(7).writeIntLE(9)),
                command(
                        new OrderCraft(7, new WorkshopOffer(9, 500), true),
                        out -> out.writeByte(0xBF)
                                .writeIntLE(7)
                                .writeIntLE(9)
                                .writeLongLE(500)
                                .writeZero(16)),
                command(new SelectTarget(7), new CExTargetActionMenu(7, 1)::write),
                command(new DispelAbnormal(9, 1_204), new CExDispel(9, 1_204, 2, 1_001)::write),
                command(OpenMap.INSTANCE, out -> out.writeByte(0x6C)),
                command(ListCursedWeapons.INSTANCE, out -> out.writeByte(0xD0).writeShortLE(0x2A)),
                command(LocateCursedWeapons.INSTANCE, out -> out.writeByte(0xD0).writeShortLE(0x2B)),
                command(ShowCastles.INSTANCE, out -> out.writeByte(0xD0).writeShortLE(0x39)),
                command(ShowFortresses.INSTANCE, out -> out.writeByte(0xD0).writeShortLE(0x3A)),
                command(ShowClanHalls.INSTANCE, out -> out.writeByte(0xD0).writeShortLE(0x3B)),
                command(ShowSeeds.INSTANCE, out -> out.writeByte(0xD0).writeShortLE(0x60)),
                command(new ShowFortressMap(101), new CExShowFortressMapInfo(101)::write),
                command(new AbandonQuest(255), new CDestroyQuest(255)::write),
                command(
                        new BuyFromShop(9, List.of(new BuyFromShop.Line(57, 3))),
                        new CBuyList(9, List.of(new CBuyList.Row(57, 3)))::write),
                command(
                        new SellToShop(9, List.of(new SellToShop.Line(7, 3))),
                        new CSellList(9, List.of(new CSellList.Row(7, 57, 3)))::write),
                command(
                        new ExchangeByList(9, 200_004, 3),
                        CMultiSellChoose.builder()
                                .listId(9)
                                .entryId(200_004)
                                .amount(3)
                                .build()::encode),
                command(new TakeRefund(9, List.of(1, 0)), new CExRefundReq(9, List.of(1, 0))::write),
                command(
                        new SaveMacro(new Macro(
                                0, 5, "A", "B", "C", List.of(new Macro.Step(MacroType.TEXT, 7, 2, "/target")))),
                        new CMakeMacro(new app.l2nx.protocol.game.p557.wire.Macro(
                                0,
                                "A",
                                "B",
                                "C",
                                5,
                                List.of(new app.l2nx.protocol.game.p557.wire.Macro.Step(3, 7, 2, "/target"))))::write),
                command(new DeleteMacro(1_000), new CDeleteMacro(1_000)::write),
                command(
                        new AttackTarget(7),
                        frame -> frame.writeBytes(ByteBufUtil.decodeHexDump(
                                "01" + "07000000" + "01000000" + "02000000" + "03000000" + "00"))),
                command(
                        new ReturnToRestartPoint(RestartPoint.CLAN_HALL),
                        new CRestartPoint(CRestartPoint.CLAN_HALL)::encode),
                command(new ClearTarget(true), new CTargetUnselected(false)::encode),
                command(new ClearTarget(false), new CTargetUnselected(true)::encode),
                command(new FollowLink("npc_1_Chat 1"), new CPassCmdToServer("npc_1_Chat 1")::encode),
                command(new FollowLink("link a/b.htm"), new CLinkHtml("a/b.htm")::write),
                command(
                        new FollowTutorialLink("link close"),
                        CTutorialLinkHtml.builder().window(1).link("close").build()::write),
                command(new ShowInventory(), CItemList.INSTANCE::write),
                command(new TakeOffItem(BodyPart.R_HAND), new CUnequipItem(0x80)::write),
                command(new TakeOffItem(BodyPart.NONE), new CUnequipItem(5)::write),
                command(new DropItem(7, 2, 10, 20, -30), new CDropItem(7, 2, 10, 20, -30)::write),
                command(new UseItem(7, true), new CUseItem(7, true)::encode),
                command(new DestroyItem(7, 2), new CDestroyItem(7, 2)::write),
                command(
                        new ArrangeInventory(List.of(new Place(7, 0), new Place(8, 3))),
                        new CExSaveInventoryOrder(List.of(
                                new CExSaveInventoryOrder.Place(7, 0), new CExSaveInventoryOrder.Place(8, 3)))::write),
                command(new ShowLinkedItem(7), new CExRqItemLink(7, 0)::write),
                command(new SwitchAutoShots(1463, true), new CExAutoSoulshot(1463, true, 0)::write),
                command(
                        new BuyFromStore(9, List.of(new BuyFromStore.Row(7, 2, 5))),
                        new CPrivateStoreBuyListSend(9, List.of(new CPrivateStoreBuyListSend.Row(7, 2, 5)))::write),
                command(
                        new SellToStore(9, List.of(new SellToStore.Row(7, 17, 2, 5))),
                        new CPrivateStoreBuyBuyListSend(9, List.of(new CPrivateStoreBuyBuyListSend.Row(7, 17, 2, 5)))
                                ::write),
                command(
                        new OpenSellStore(true, List.of(new OpenSellStore.Row(7, 2, 5))),
                        new CPrivateStoreListSet(true, List.of(new CPrivateStoreListSet.Row(7, 2, 5)))::write),
                command(new OpenSellStore(false, List.of()), new CPrivateStoreListSet(false, List.of())::write),
                command(
                        new OpenBuyStore(List.of(new OpenBuyStore.Row(17, 2, 5))),
                        new CPrivateStoreBuyListSet(List.of(new CPrivateStoreBuyListSet.Row(17, 5, 2, 5)))::write),
                command(new CloseStore(), out -> out.writeByte(0x96)),
                command(new CloseStore(), out -> out.writeByte(0x9C)),
                command(new WriteSign(PrivateStoreType.SELL, "Hi"), out -> sign(out.writeByte(0x97), "Hi")),
                command(new WriteSign(PrivateStoreType.BUY, null), out -> sign(out.writeByte(0x9D), "")),
                command(
                        new WriteSign(PrivateStoreType.PACKAGE_SELL, "Hi"),
                        out -> sign(out.writeByte(0xD0).writeShortLE(0x47), "Hi")),
                command(new AskForExchange(7), new CTradeRequest(7)::write),
                command(new AnswerExchange(true), new CTradeStart(true)::write),
                command(new OfferItem(7, 2), new CTradeAdd(1, 7, 2)::write),
                command(new ConfirmExchange(false), new CTradeDone(false)::write),
                command(
                        new DepositItems(List.of(new ItemAmount(7, 2))),
                        new CWarehouseDepositList(List.of(new WarehouseItem(7, 2)))::write),
                command(
                        new WithdrawItems(List.of(new ItemAmount(7, 2))),
                        new CWarehouseWithdrawList(List.of(new WarehouseItem(7, 2)))::write),
                command(new ListMailableItems(), CExRequestPostItemList.INSTANCE::write),
                command(new ListReceivedMail(), CExRequestReceivedPostList.INSTANCE::write),
                command(new ListSentMail(), CExRequestSentPostList.INSTANCE::encode),
                command(
                        SendMail.builder()
                                .receiverName("Bob")
                                .subject("Hi")
                                .items(List.of(new ItemCount(7, 2)))
                                .build(),
                        CExSendPost.builder()
                                .receiverName("Bob")
                                .subject("Hi")
                                .attachments(List.of(new CExSendPost.Attachment(7, 2)))
                                .codAdena(500)
                                .build()::encode),
                command(
                        SendMail.builder()
                                .receiverName("Bob")
                                .subject("Hi")
                                .body("Text")
                                .items(List.of(new ItemCount(7, 2)))
                                .codAdena(500L)
                                .build(),
                        CExSendPost.builder()
                                .receiverName("Bob")
                                .cashOnDelivery(true)
                                .subject("Hi")
                                .body("Text")
                                .attachments(List.of(new CExSendPost.Attachment(7, 2)))
                                .codAdena(500)
                                .build()::encode),
                command(new OpenReceivedMail(MAIL), new CExRequestReceivedPost(1)::encode),
                command(new ReceiveAttachments(MAIL), new CExReceivePost(1)::encode),
                command(new ReturnMail(MAIL), new CExRejectPost(1)::encode),
                command(new DeleteReceivedMail(List.of(MAIL)), new CExDeleteReceivedPost(List.of(1, 99))::encode),
                command(new OpenSentMail(MAIL), new CExRequestSentPost(1)::write),
                command(new CancelMail(MAIL), new CExCancelSendPost(1)::encode),
                command(new DeleteSentMail(List.of(MAIL)), new CExDeleteSentPost(List.of(1))::encode),
                command(new FollowTutorialLink("Script A 1"), new CTutorialPassCmdToServer("Script A 1")::write),
                command(
                        CreateCharacter.builder()
                                .name("Alice")
                                .female(true)
                                .classId(18)
                                .hairStyle(2)
                                .hairColor(3)
                                .face(1)
                                .build(),
                        CCharacterCreate.builder()
                                .name("Alice")
                                .race(1)
                                .female(true)
                                .classId(18)
                                .hairStyle(2)
                                .hairColor(3)
                                .face(1)
                                .build()::write),
                command(
                        new EnterWorld(route()),
                        CEnterWorld.builder()
                                .tracert(new byte[] {
                                    10, 0, 0, 1, (byte) 192, (byte) 168, 1, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0
                                })
                                .unknown5(new byte[CEnterWorld.UNKNOWN5_BYTES])
                                .build()::encode),
                command(new ListManorCastles(), CExReqManorList.INSTANCE::encode),
                command(new LoadKeyMapping("p557"), CExLoadUiSetting.INSTANCE::encode),
                command(
                        SendChat.builder()
                                .text("hi")
                                .type(ChatType.WHISPER)
                                .target("Bob")
                                .build(),
                        CSay2.builder()
                                .text("hi")
                                .channel(CSay2.WHISPER)
                                .target("Bob")
                                .build()::write),
                command(new StopSnooping(7), new CSnoopQuit(7)::write),
                command(
                        MoveTo.builder()
                                .targetX(1)
                                .targetY(2)
                                .targetZ(3)
                                .originX(4)
                                .originY(5)
                                .originZ(6)
                                .input(MoveInput.MOUSE)
                                .build(),
                        CMoveToLocation.builder()
                                .targetX(1)
                                .targetY(2)
                                .targetZ(3)
                                .originX(4)
                                .originY(5)
                                .originZ(6)
                                .mouse(true)
                                .build()::write),
                command(
                        MoveTo.builder().input(MoveInput.KEYBOARD).build(),
                        CMoveToLocation.builder().build()::write),
                command(
                        ReportPosition.builder().x(1).y(2).z(3).heading(4).build(),
                        CValidatePosition.builder()
                                .x(1)
                                .y(2)
                                .z(3)
                                .heading(4)
                                .vehicleId(5)
                                .build()::encode),
                command(
                        MoveBlocked.builder().x(1).y(2).z(3).heading(4).build(),
                        CCanNotMoveAnymore.builder().x(1).y(2).z(3).heading(4).build()::write),
                command(new CompleteTeleport(), CAppearing.INSTANCE::encode),
                command(new BoardBoat(5, 1, 2, 3), out -> ints(out.writeByte(0x53), 5, 1, 2, 3)),
                command(new LeaveBoat(5, 1, 2, 3), out -> ints(out.writeByte(0x54), 5, 1, 2, 3)),
                command(
                        WalkOnBoat.builder()
                                .boatHandle(5)
                                .x(1)
                                .y(2)
                                .z(3)
                                .originX(4)
                                .originY(6)
                                .originZ(7)
                                .build(),
                        out -> ints(out.writeByte(0x75), 5, 1, 2, 3, 4, 6, 7)),
                command(
                        StopOnBoat.builder()
                                .boatHandle(5)
                                .x(1)
                                .y(2)
                                .z(3)
                                .heading(4)
                                .build(),
                        out -> ints(out.writeByte(0x76), 5, 1, 2, 3, 4)),
                command(
                        WalkOnAirship.builder()
                                .airshipHandle(5)
                                .x(1)
                                .y(2)
                                .z(3)
                                .originX(4)
                                .originY(6)
                                .originZ(7)
                                .build(),
                        out -> ints(out.writeByte(0xD0).writeShortLE(0x20), 5, 1, 2, 3, 4, 6, 7)),
                command(
                        new SteerAirship(new Steering.Course(1, 2)),
                        out -> ints(out.writeByte(0xD0).writeShortLE(0x35), 0, 1, 2)));
    }

    private static void ints(ByteBuf out, int... numbers) {
        for (int number : numbers) {
            out.writeIntLE(number);
        }
    }

    private static List<Inet4Address> route() {
        return Stream.of("10.0.0.1", "192.168.1.2", "0.0.0.0", "0.0.0.0", "0.0.0.0")
                .map(Inet4Address::ofLiteral)
                .toList();
    }

    @Test
    void decode_shouldReadAKeyMappingInTheFormatOfThisClient() {
        final ByteBuf frame = Unpooled.buffer();
        new CExSaveUiSetting(new byte[] {1, 2}).write(frame);

        assertThat(adapter.lookup(frame).decoder().decode(frame, connection))
                .isInstanceOfSatisfying(SaveKeyMapping.class, command -> {
                    assertThat(command.format()).isEqualTo("p557");
                    assertThat(command.mapping()).containsExactly(1, 2);
                });
    }

    private static void sign(ByteBuf out, String title) {
        title.chars().forEach(out::writeShortLE);
        out.writeZero(2);
    }

    private static Arguments command(Object expected, Consumer<ByteBuf> packet) {
        return Arguments.of(expected, packet);
    }

    @Test
    void lookup_shouldReadOnlyTheLoginBeforeAuthentication() {
        final ByteBuf frame = Unpooled.buffer();
        CLogin.builder()
                .login("Alice")
                .playOk1(1)
                .playOk2(2)
                .loginOk1(3)
                .loginOk2(4)
                .extension(new byte[0])
                .hwid(new byte[CLogin.HWID_BYTES])
                .build()
                .encode(frame);

        assertThat(adapter.inboundRoutes())
                .filteredOn(OpcodeTable.Route::preAuth)
                .hasSize(1);
        assertThat(adapter.lookup(frame).decoder().decode(frame, connection))
                .isInstanceOfSatisfying(Authenticate.class, command -> {
                    assertThat(command.login()).isEqualTo("alice");
                    assertThat(command.key().playOk1()).isEqualTo(1);
                    assertThat(command.key().loginOk2()).isEqualTo(4);
                });
    }

    @Test
    void lookup_shouldKnowEveryOpcodeTheClientSends() {
        for (int opcode = 0; opcode < P557Inbound.EX_PREFIX; opcode++) {
            assertThat(adapter.lookup(Unpooled.buffer().writeByte(opcode)))
                    .as("0x%02X", opcode)
                    .isNotNull();
        }
        for (int opcode = 0; opcode <= P557Inbound.LAST_EX_OPCODE; opcode++) {
            assertThat(adapter.lookup(
                            Unpooled.buffer().writeByte(P557Inbound.EX_PREFIX).writeShortLE(opcode)))
                    .as("0xD0:0x%02X", opcode)
                    .isNotNull();
        }
    }

    @Test
    void decode_shouldIgnoreAndCountAPacketWithoutACommand() {
        final ByteBuf historyOfRooms = Unpooled.wrappedBuffer(HexFormat.of().parseHex("d01e01"));

        assertThat(adapter.lookup(historyOfRooms).decoder().decode(historyOfRooms, connection))
                .isSameAs(OpcodeTable.IGNORED);
        assertThat(meters.get("l2nx.network.unsupported")
                        .tags("protocol", "p557", "direction", "in", "type", "0xD0:0x11E")
                        .counter()
                        .count())
                .isEqualTo(1);
    }

    /** The handler closes the connection for a channel without a type; a click on the world channel must not do that. */
    @Test
    void decode_shouldDropAChannelOnlyTheClientHas_andPassAForgedOneWithoutAType() {
        assertThat(say(25)).isSameAs(OpcodeTable.IGNORED);
        assertThat(say(99))
                .isInstanceOfSatisfying(
                        SendChat.class, command -> assertThat(command.type()).isNull());
        assertThat(say(1))
                .isEqualTo(SendChat.builder().text("hi").type(ChatType.SHOUT).build());
    }

    private Object say(int channel) {
        final ByteBuf frame = Unpooled.buffer();
        CSay2.builder().text("hi").channel(channel).build().write(frame);
        return adapter.lookup(frame).decoder().decode(frame, connection);
    }

    private static String payload(ByteBuf frame) {
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
