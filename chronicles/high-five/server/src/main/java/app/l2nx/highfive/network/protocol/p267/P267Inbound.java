/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267;

import app.l2nx.engine.core.session.command.Command;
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
import app.l2nx.highfive.action.command.ClearTarget;
import app.l2nx.highfive.action.command.ClickObject;
import app.l2nx.highfive.admin.command.InspectPlayer;
import app.l2nx.highfive.admin.command.UseAdminCommand;
import app.l2nx.highfive.augmentation.command.PlaceGemstones;
import app.l2nx.highfive.augmentation.command.PlaceItemForRemoval;
import app.l2nx.highfive.augmentation.command.PlaceItemToAugment;
import app.l2nx.highfive.augmentation.command.PlaceLifeStone;
import app.l2nx.highfive.augmentation.command.RemoveAugmentation;
import app.l2nx.highfive.augmentation.command.RollAugmentation;
import app.l2nx.highfive.block.command.UseBlockList;
import app.l2nx.highfive.character.command.AnswerCoupleGesture;
import app.l2nx.highfive.character.command.CreateCharacter;
import app.l2nx.highfive.character.command.DeleteCharacter;
import app.l2nx.highfive.character.command.EndMovie;
import app.l2nx.highfive.character.command.EnterWorld;
import app.l2nx.highfive.character.command.ListCharacters;
import app.l2nx.highfive.character.command.ListStartingClasses;
import app.l2nx.highfive.character.command.Logout;
import app.l2nx.highfive.character.command.RecolorTitle;
import app.l2nx.highfive.character.command.ResetTitle;
import app.l2nx.highfive.character.command.Restart;
import app.l2nx.highfive.character.command.RestoreCharacter;
import app.l2nx.highfive.character.command.SelectCharacter;
import app.l2nx.highfive.chat.command.RunUserCommand;
import app.l2nx.highfive.chat.command.SendChat;
import app.l2nx.highfive.chat.command.StopSnooping;
import app.l2nx.highfive.clan.command.AnswerAllianceInvitation;
import app.l2nx.highfive.clan.command.AnswerClanInvitation;
import app.l2nx.highfive.clan.command.AskClanName;
import app.l2nx.highfive.clan.command.AskCrest;
import app.l2nx.highfive.clan.command.ChangeSponsor;
import app.l2nx.highfive.clan.command.ChangeTitle;
import app.l2nx.highfive.clan.command.DeclareWar;
import app.l2nx.highfive.clan.command.DissolveAlliance;
import app.l2nx.highfive.clan.command.EndWar;
import app.l2nx.highfive.clan.command.ExchangeMembers;
import app.l2nx.highfive.clan.command.ExpelFromAlliance;
import app.l2nx.highfive.clan.command.ExpelFromClan;
import app.l2nx.highfive.clan.command.InviteToAlliance;
import app.l2nx.highfive.clan.command.InviteToClan;
import app.l2nx.highfive.clan.command.LeaveAlliance;
import app.l2nx.highfive.clan.command.LeaveClan;
import app.l2nx.highfive.clan.command.ManageRank;
import app.l2nx.highfive.clan.command.SetMemberRank;
import app.l2nx.highfive.clan.command.ShowAlliance;
import app.l2nx.highfive.clan.command.ShowClan;
import app.l2nx.highfive.clan.command.ShowMember;
import app.l2nx.highfive.clan.command.ShowMemberRank;
import app.l2nx.highfive.clan.command.ShowRanks;
import app.l2nx.highfive.clan.command.ShowWars;
import app.l2nx.highfive.clan.command.UploadCrest;
import app.l2nx.highfive.combat.command.AttackTarget;
import app.l2nx.highfive.combat.command.ReturnToRestartPoint;
import app.l2nx.highfive.communityboard.command.OpenBoard;
import app.l2nx.highfive.communityboard.command.WriteOnBoard;
import app.l2nx.highfive.config.DevelopmentConfig;
import app.l2nx.highfive.cursedweapon.command.ListCursedWeapons;
import app.l2nx.highfive.cursedweapon.command.LocateCursedWeapons;
import app.l2nx.highfive.duel.command.AnswerDuelChallenge;
import app.l2nx.highfive.duel.command.ChallengeToDuel;
import app.l2nx.highfive.duel.command.SurrenderDuel;
import app.l2nx.highfive.enchant.SkillEnchantKind;
import app.l2nx.highfive.enchant.command.CancelEnchant;
import app.l2nx.highfive.enchant.command.EnchantAttribute;
import app.l2nx.highfive.enchant.command.EnchantItem;
import app.l2nx.highfive.enchant.command.EnchantSkill;
import app.l2nx.highfive.enchant.command.PutEnchantItem;
import app.l2nx.highfive.enchant.command.PutEnchantSupport;
import app.l2nx.highfive.enchant.command.RemoveAttribute;
import app.l2nx.highfive.enchant.command.ShowSkillEnchantPrice;
import app.l2nx.highfive.enchant.command.ShowSkillEnchants;
import app.l2nx.highfive.exchange.command.AnswerExchange;
import app.l2nx.highfive.exchange.command.AskForExchange;
import app.l2nx.highfive.exchange.command.ConfirmExchange;
import app.l2nx.highfive.exchange.command.OfferItem;
import app.l2nx.highfive.fishing.command.ShowFishingRanking;
import app.l2nx.highfive.freight.command.SendFreight;
import app.l2nx.highfive.freight.command.ShowSendableFreight;
import app.l2nx.highfive.friend.command.AnswerFriendInvitation;
import app.l2nx.highfive.friend.command.EndFriendship;
import app.l2nx.highfive.friend.command.InviteFriend;
import app.l2nx.highfive.friend.command.ListFriends;
import app.l2nx.highfive.friend.command.SayToFriend;
import app.l2nx.highfive.henna.command.DrawHenna;
import app.l2nx.highfive.henna.command.EraseHenna;
import app.l2nx.highfive.henna.command.PreviewHenna;
import app.l2nx.highfive.henna.command.PreviewHennaErasure;
import app.l2nx.highfive.henna.command.ShowDrawnHennas;
import app.l2nx.highfive.henna.command.ShowHennaOffers;
import app.l2nx.highfive.html.command.FollowLink;
import app.l2nx.highfive.html.command.FollowTutorialLink;
import app.l2nx.highfive.inventory.command.ArrangeInventory;
import app.l2nx.highfive.inventory.command.CrystallizeItem;
import app.l2nx.highfive.inventory.command.DestroyItem;
import app.l2nx.highfive.inventory.command.DropItem;
import app.l2nx.highfive.inventory.command.ShowInventory;
import app.l2nx.highfive.inventory.command.ShowLinkedItem;
import app.l2nx.highfive.inventory.command.SwitchAutoShots;
import app.l2nx.highfive.inventory.command.TakeOffItem;
import app.l2nx.highfive.inventory.command.UseItem;
import app.l2nx.highfive.itemauction.command.BidInItemAuction;
import app.l2nx.highfive.itemauction.command.ShowItemAuction;
import app.l2nx.highfive.login.command.AskSecondaryPassword;
import app.l2nx.highfive.login.command.Authenticate;
import app.l2nx.highfive.login.command.EnterSecondaryPassword;
import app.l2nx.highfive.login.command.SetSecondaryPassword;
import app.l2nx.highfive.mail.command.AddMailContact;
import app.l2nx.highfive.mail.command.RemoveMailContact;
import app.l2nx.highfive.mail.command.ShowMailContacts;
import app.l2nx.highfive.mail.command.ShowMailFriends;
import app.l2nx.highfive.manor.command.BuySeeds;
import app.l2nx.highfive.manor.command.ListManorCastles;
import app.l2nx.highfive.manor.command.PlanCrops;
import app.l2nx.highfive.manor.command.PlanSeeds;
import app.l2nx.highfive.manor.command.SellCrops;
import app.l2nx.highfive.matching.command.AnswerPartyRoomInvitation;
import app.l2nx.highfive.matching.command.DismissChannelRoom;
import app.l2nx.highfive.matching.command.DismissPartyRoom;
import app.l2nx.highfive.matching.command.EnterChannelRoom;
import app.l2nx.highfive.matching.command.InviteToPartyRoom;
import app.l2nx.highfive.matching.command.LeaveChannelRoom;
import app.l2nx.highfive.matching.command.LeavePartyRoom;
import app.l2nx.highfive.matching.command.ListChannelLeaders;
import app.l2nx.highfive.matching.command.ListChannelRooms;
import app.l2nx.highfive.matching.command.ListPartyRooms;
import app.l2nx.highfive.matching.command.ListPartySeekers;
import app.l2nx.highfive.matching.command.OustFromChannelRoom;
import app.l2nx.highfive.matching.command.OustFromPartyRoom;
import app.l2nx.highfive.matching.command.StopSeekingParty;
import app.l2nx.highfive.minigame.command.ChangeBlockCheckerEntry;
import app.l2nx.highfive.minigame.command.ShowEventRanking;
import app.l2nx.highfive.minigame.command.VoteForBlockChecker;
import app.l2nx.highfive.movement.command.CompleteTeleport;
import app.l2nx.highfive.movement.command.EndTurn;
import app.l2nx.highfive.movement.command.MoveBlocked;
import app.l2nx.highfive.movement.command.MoveTo;
import app.l2nx.highfive.movement.command.ReportPosition;
import app.l2nx.highfive.movement.command.StartTurn;
import app.l2nx.highfive.network.protocol.AccountDecoders;
import app.l2nx.highfive.network.protocol.AdminDecoders;
import app.l2nx.highfive.network.protocol.BoardDecoders;
import app.l2nx.highfive.network.protocol.BookmarkDecoders;
import app.l2nx.highfive.network.protocol.ChannelRoomDecoders;
import app.l2nx.highfive.network.protocol.CommandCosts;
import app.l2nx.highfive.network.protocol.DuelDecoders;
import app.l2nx.highfive.network.protocol.InboundDecoder;
import app.l2nx.highfive.network.protocol.MallDecoders;
import app.l2nx.highfive.network.protocol.ManorDecoders;
import app.l2nx.highfive.network.protocol.MinigameDecoders;
import app.l2nx.highfive.network.protocol.MovieDecoders;
import app.l2nx.highfive.network.protocol.OlympiadDecoders;
import app.l2nx.highfive.network.protocol.OpcodeTable;
import app.l2nx.highfive.network.protocol.OpcodeTable.RouteKind;
import app.l2nx.highfive.network.protocol.PetitionDecoders;
import app.l2nx.highfive.network.protocol.RecordDecoders;
import app.l2nx.highfive.network.protocol.SecondaryPasswordDecoders;
import app.l2nx.highfive.network.protocol.SiegeDecoders;
import app.l2nx.highfive.network.protocol.TerritoryDecoders;
import app.l2nx.highfive.network.protocol.TryOnDecoders;
import app.l2nx.highfive.network.protocol.VehicleDecoders;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPackets;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ExClientPackets;
import app.l2nx.highfive.network.protocol.p267.decoder.ActionDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.AugmentationDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.BlockDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.CharacterDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.ChatDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.ClanDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.CombatDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.CursedWeaponDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.EnchantDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.ExchangeDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.FreightDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.FriendDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.HennaDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.HtmlDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.InventoryDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.LoginDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.MailDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.MatchingDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.MovementDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.PartyDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.PetDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.QuestDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.QuestionDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.RecipeDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.ResidenceDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.SevenSignsDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.ShopDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.ShortcutDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.SkillDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.StoreDecoders;
import app.l2nx.highfive.network.protocol.p267.decoder.WarehouseDecoders;
import app.l2nx.highfive.network.protocol.p267.wire.CSnoopQuit;
import app.l2nx.highfive.npcservice.command.TakePremiumItem;
import app.l2nx.highfive.olympiad.command.LeaveOlympiadMatch;
import app.l2nx.highfive.olympiad.command.SetHeroWords;
import app.l2nx.highfive.olympiad.command.ShowOlympiadMatches;
import app.l2nx.highfive.party.command.AnswerCommandChannelInvitation;
import app.l2nx.highfive.party.command.AnswerPartyDistribution;
import app.l2nx.highfive.party.command.AnswerPartyInvitation;
import app.l2nx.highfive.party.command.ChangePartyLeader;
import app.l2nx.highfive.party.command.DismissPartyFromChannel;
import app.l2nx.highfive.party.command.DismissPartyMember;
import app.l2nx.highfive.party.command.InviteToCommandChannel;
import app.l2nx.highfive.party.command.InviteToParty;
import app.l2nx.highfive.party.command.LeaveParty;
import app.l2nx.highfive.party.command.ProposePartyDistribution;
import app.l2nx.highfive.party.command.ShowPartyOfChannel;
import app.l2nx.highfive.pet.command.GiveToPet;
import app.l2nx.highfive.pet.command.NamePet;
import app.l2nx.highfive.pet.command.SendPetToPickUp;
import app.l2nx.highfive.pet.command.TakeFromPet;
import app.l2nx.highfive.pet.command.UsePetItem;
import app.l2nx.highfive.petition.command.CancelPetition;
import app.l2nx.highfive.petition.command.ListGameMasters;
import app.l2nx.highfive.petition.command.RatePetition;
import app.l2nx.highfive.petition.command.SubmitPetition;
import app.l2nx.highfive.quest.command.AbandonQuest;
import app.l2nx.highfive.quest.command.PressTutorialMark;
import app.l2nx.highfive.quest.command.ReportTutorialEvent;
import app.l2nx.highfive.quest.command.ShowQuestLog;
import app.l2nx.highfive.question.command.AnswerQuestion;
import app.l2nx.highfive.raidboss.command.ShowRaidPoints;
import app.l2nx.highfive.recipe.command.CraftItem;
import app.l2nx.highfive.recipe.command.ForgetRecipe;
import app.l2nx.highfive.recipe.command.OpenRecipeBook;
import app.l2nx.highfive.recipe.command.OpenWorkshop;
import app.l2nx.highfive.recipe.command.OrderCraft;
import app.l2nx.highfive.recipe.command.SetWorkshopTitle;
import app.l2nx.highfive.recipe.command.ShowCraft;
import app.l2nx.highfive.recipe.command.ShowWorkshop;
import app.l2nx.highfive.recipe.command.ShowWorkshopCraft;
import app.l2nx.highfive.replication.command.ResendSurroundings;
import app.l2nx.highfive.residence.command.ShowCastles;
import app.l2nx.highfive.residence.command.ShowClanHalls;
import app.l2nx.highfive.residence.command.ShowFortressMap;
import app.l2nx.highfive.residence.command.ShowFortresses;
import app.l2nx.highfive.residence.command.ShowSeeds;
import app.l2nx.highfive.session.GameContext;
import app.l2nx.highfive.sevensigns.command.OpenMap;
import app.l2nx.highfive.sevensigns.command.ShowSevenSigns;
import app.l2nx.highfive.shop.command.BuyFromShop;
import app.l2nx.highfive.shop.command.BuyMallProduct;
import app.l2nx.highfive.shop.command.ExchangeByList;
import app.l2nx.highfive.shop.command.SellToShop;
import app.l2nx.highfive.shop.command.ShowGamePoints;
import app.l2nx.highfive.shop.command.ShowMallProduct;
import app.l2nx.highfive.shop.command.ShowMallProducts;
import app.l2nx.highfive.shop.command.ShowRecentMallProducts;
import app.l2nx.highfive.shop.command.TakeRefund;
import app.l2nx.highfive.shop.command.TryOnItems;
import app.l2nx.highfive.shortcut.command.DeleteMacro;
import app.l2nx.highfive.shortcut.command.LoadKeyMapping;
import app.l2nx.highfive.shortcut.command.PlaceShortcut;
import app.l2nx.highfive.shortcut.command.RemoveShortcut;
import app.l2nx.highfive.shortcut.command.SaveKeyMapping;
import app.l2nx.highfive.shortcut.command.SaveMacro;
import app.l2nx.highfive.siege.command.ChangeSiegeEntry;
import app.l2nx.highfive.siege.command.ChooseSiegeTime;
import app.l2nx.highfive.siege.command.DecideSiegeDefender;
import app.l2nx.highfive.siege.command.ShowFortressSieges;
import app.l2nx.highfive.siege.command.ShowSiegeAttackers;
import app.l2nx.highfive.siege.command.ShowSiegeDefenders;
import app.l2nx.highfive.skill.command.AskSkillToLearn;
import app.l2nx.highfive.skill.command.DispelAbnormal;
import app.l2nx.highfive.skill.command.LearnSkill;
import app.l2nx.highfive.skill.command.ShowCooldowns;
import app.l2nx.highfive.skill.command.ShowSkills;
import app.l2nx.highfive.skill.command.UseSkill;
import app.l2nx.highfive.teleport.command.LeaveObservation;
import app.l2nx.highfive.territory.command.ChangeTerritoryWarEntry;
import app.l2nx.highfive.territory.command.ShowTerritories;
import app.l2nx.highfive.trade.command.BuyFromStore;
import app.l2nx.highfive.trade.command.CloseStore;
import app.l2nx.highfive.trade.command.EditBuyList;
import app.l2nx.highfive.trade.command.OpenBuyStore;
import app.l2nx.highfive.trade.command.OpenSellStore;
import app.l2nx.highfive.trade.command.SellToStore;
import app.l2nx.highfive.trade.command.WriteSign;
import app.l2nx.highfive.vehicle.command.BoardBoat;
import app.l2nx.highfive.vehicle.command.LeaveBoat;
import app.l2nx.highfive.vehicle.command.SteerAirship;
import app.l2nx.highfive.vehicle.command.StopOnBoat;
import app.l2nx.highfive.vehicle.command.WalkOnAirship;
import app.l2nx.highfive.vehicle.command.WalkOnBoat;
import app.l2nx.highfive.vitality.command.Recommend;
import app.l2nx.highfive.warehouse.command.DepositItems;
import app.l2nx.highfive.warehouse.command.WithdrawItems;
import app.l2nx.protocol.game.p267.clientpackets.GameClientExOpcode;
import app.l2nx.protocol.game.p267.clientpackets.GameClientOpcode;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;

/**
 * Ported packets decode to commands; every other packet of {@link ClientPackets}/{@link ExClientPackets} is a legacy
 * route. A ported packet leaves the enums, so a route is never both.
 */
@Slf4j
public final class P267Inbound {
    static final int EX_PREFIX = 0xD0;
    private static final int NET_PING_ANSWER = 0xB1;
    // TODO: take the opcode and the record from l2-protocol (l2nx/nx-gs-adapter#93).
    private static final int LOGOUT = 0x00;
    private static final int REQUEST_LINK_HTML = 0x22;
    private static final int REQUEST_BYPASS = 0x23;
    private static final int REQUEST_SHORTCUT_REG = 0x3D;
    private static final int REQUEST_ACQUIRE_SKILL_INFO = 0x73;
    private static final int REQUEST_ACQUIRE_SKILL = 0x7C;
    private static final int REQUEST_SEND_FRIEND_MSG = 0x6B;
    private static final int REQUEST_SET_PLEDGE_CREST = 0x09;
    private static final int REQUEST_PLEDGE_INFO = 0x65;
    private static final int REQUEST_PLEDGE_CREST = 0x67;
    private static final int REQUEST_SET_ALLY_CREST = 0x91;
    private static final int REQUEST_ALLY_INFO = 0x2E;
    private static final int REQUEST_JOIN_ALLY = 0x8C;
    private static final int REQUEST_ANSWER_JOIN_ALLY = 0x8D;
    private static final int ALLY_LEAVE = 0x8E;
    private static final int ALLY_DISMISS = 0x8F;
    private static final int REQUEST_DISMISS_ALLY = 0x90;
    private static final int REQUEST_ALLY_CREST = 0x92;
    private static final int REQUEST_PLEDGE_CREST_LARGE = 0x10;
    private static final int REQUEST_SET_PLEDGE_CREST_LARGE = 0x11;
    private static final int REQUEST_PLEDGE_POWER = 0xCC;
    private static final int REQUEST_PLEDGE_SET_ACADEMY_MASTER = 0x12;
    private static final int REQUEST_PLEDGE_POWER_GRADE_LIST = 0x13;
    private static final int REQUEST_PLEDGE_MEMBER_POWER_INFO = 0x14;
    private static final int REQUEST_PLEDGE_SET_MEMBER_POWER_GRADE = 0x15;
    private static final int REQUEST_PLEDGE_MEMBER_INFO = 0x16;
    private static final int REQUEST_PLEDGE_REORGANIZE_MEMBER = 0x2C;
    private static final int REQUEST_GET_ITEM_FROM_PET = 0x2C;
    private static final int REQUEST_PET_USE_ITEM = 0x94;
    private static final int REQUEST_GIVE_ITEM_TO_PET = 0x95;
    private static final int REQUEST_PET_GET_ITEM = 0x98;
    private static final int NAME_PET = 0x93;
    private static final int CHANGE_BLOCK_CHECKER_ENTRY = 0x5A;
    private static final int VOTE_FOR_BLOCK_CHECKER = 0x5C;
    private static final int BID_IN_ITEM_AUCTION = 0x39;
    private static final int SHOW_ITEM_AUCTION = 0x3A;
    private static final int SHOW_GAME_POINTS = 0x89;
    private static final int SHOW_MALL_PRODUCTS = 0x8A;
    private static final int SHOW_MALL_PRODUCT = 0x8B;
    private static final int BUY_MALL_PRODUCT = 0x8C;
    private static final int SHOW_RECENT_MALL_PRODUCTS = 0x8D;
    private static final int ADD_MAIL_CONTACT = 0x84;
    private static final int REMOVE_MAIL_CONTACT = 0x85;
    private static final int SHOW_MAIL_CONTACTS = 0x86;
    private static final int SHOW_MAIL_FRIENDS = 0x87;
    private static final int LOAD_KEY_MAPPING = 0x21;
    private static final int SAVE_KEY_MAPPING = 0x22;
    private static final int SHOW_EVENT_RANKING = 0x7B;
    private static final int CLOSE_SHOP = 0x76;
    private static final int INSPECT_PLAYER = 0x7E;
    private static final int RESEND_SURROUNDINGS = 0x6E;
    private static final int LIST_STARTING_CLASSES = 0x13;
    private static final int LIST_MANOR_CASTLES = 0x01;
    private static final int RECOLOR_TITLE = 0x4F;
    private static final int RESET_TITLE = 0x50;
    private static final int TAKE_PREMIUM_ITEM = 0x52;
    private static final int SHOW_SEVEN_SIGNS = 0xC8;
    private static final int SHOW_RAID_POINTS = 0x40;
    private static final int SHOW_FISHING_RANKING = 0x18;
    private static final int BUY_SEEDS = 0xC5;
    private static final int SELL_CROPS = 0x02;
    private static final int PLAN_SEEDS = 0x03;
    private static final int PLAN_CROPS = 0x04;
    private static final int LEAVE_OBSERVATION = 0xC1;
    private static final int SET_HERO_WORDS = 0x05;
    private static final int LEAVE_OLYMPIAD_MATCH = 0x29;
    private static final int OLYMPIAD_MATCHES = 0x2E;
    private static final int REFRESH_OLYMPIAD_MATCHES = 0x88;
    private static final int ASK_SECONDARY_PASSWORD = 0x93;
    private static final int ENTER_SECONDARY_PASSWORD = 0x94;
    private static final int SET_SECONDARY_PASSWORD = 0x95;
    private static final int SHOW_SIEGE_ATTACKERS = 0xAB;
    private static final int SHOW_SIEGE_DEFENDERS = 0xAC;
    private static final int CHANGE_SIEGE_ENTRY = 0xAD;
    private static final int DECIDE_SIEGE_DEFENDER = 0xAE;
    private static final int CHOOSE_SIEGE_TIME = 0xAF;
    private static final int SHOW_FORTRESS_SIEGES = 0x3F;
    private static final int CHANGE_TERRITORY_WAR_ENTRY = 0x57;
    private static final int SHOW_TERRITORIES = 0x58;
    private static final int CHALLENGE_TO_DUEL = 0x1B;
    private static final int ANSWER_DUEL_CHALLENGE = 0x1C;
    private static final int SURRENDER_DUEL = 0x45;
    private static final int END_MOVIE = 0x5B;
    private static final int SUBMIT_PETITION = 0x89;
    private static final int CANCEL_PETITION = 0x8A;
    private static final int RATE_PETITION = 0xC9;
    private static final int LIST_GAME_MASTERS = 0x8B;
    private static final int OPEN_BOARD = 0x5E;
    private static final int WRITE_ON_BOARD = 0x24;
    private static final int TRY_ON_ITEMS = 0xC7;
    private static final int PRESS_TUTORIAL_MARK = 0x87;
    private static final int REPORT_TUTORIAL_EVENT = 0x88;
    private static final int CRYSTALLIZE_ITEM = 0x2F;
    private static final int REQUEST_START_PLEDGE_WAR = 0x03;
    private static final int REQUEST_STOP_PLEDGE_WAR = 0x05;
    private static final int REQUEST_SURRENDER_PLEDGE_WAR = 0x07;
    private static final int REQUEST_PLEDGE_WAR_LIST = 0x17;
    private static final int REQUEST_GIVE_NICK_NAME = 0x0B;
    private static final int REQUEST_JOIN_PLEDGE = 0x26;
    private static final int REQUEST_ANSWER_JOIN_PLEDGE = 0x27;
    private static final int REQUEST_WITHDRAWAL_PLEDGE = 0x28;
    private static final int REQUEST_OUST_PLEDGE_MEMBER = 0x29;
    private static final int REQUEST_PLEDGE_MEMBER_LIST = 0x4D;
    private static final int REQUEST_BLOCK = 0xA9;
    private static final int SEND_BYPASS_BUILD_CMD = 0x74;
    private static final int BYPASS_USER_CMD = 0xB3;
    private static final int OPEN_RECIPE_BOOK = 0xB5;
    private static final int FORGET_RECIPE = 0xB6;
    private static final int SHOW_CRAFT = 0xB7;
    private static final int CRAFT_ITEM = 0xB8;
    private static final int SET_WORKSHOP_TITLE = 0xBA;
    private static final int OPEN_WORKSHOP = 0xBB;
    private static final int CLOSE_WORKSHOP = 0xBC;
    private static final int SHOW_WORKSHOP = 0xC0;
    private static final int SHOW_WORKSHOP_CRAFT = 0xBE;
    private static final int ORDER_CRAFT = 0xBF;
    private static final int RECOMMEND = 0x7E;
    private static final int START_ROTATING = 0x5B;
    private static final int FINISH_ROTATING = 0x5C;
    private static final int REQUEST_FRIEND_INVITE = 0x77;
    private static final int REQUEST_ANSWER_FRIEND_INVITE = 0x78;
    private static final int REQUEST_FRIEND_LIST = 0x79;
    private static final int REQUEST_FRIEND_DEL = 0x7A;
    private static final int REQUEST_JOIN_PARTY = 0x42;
    private static final int REQUEST_ANSWER_JOIN_PARTY = 0x43;
    private static final int REQUEST_WITH_DRAWAL_PARTY = 0x44;
    private static final int REQUEST_OUST_PARTY_MEMBER = 0x45;
    private static final int REQUEST_CHANGE_PARTY_LEADER = 0x0C;
    private static final int REQUEST_PARTY_LOOT_MODIFICATION = 0x78;
    private static final int ANSWER_PARTY_LOOT_MODIFICATION = 0x79;
    private static final int REQUEST_QUEST_LIST = 0x62;
    private static final int REQUEST_SKILL_COOL_TIME = 0xA6;
    private static final int REQUEST_SKILL_LIST = 0x50;
    private static final int PARTY_ROOMS = 0x7F;
    private static final int LIST_CHANNEL_ROOMS = 0x5D;
    private static final int MANAGE_CHANNEL_ROOM = 0x5E;
    private static final int ENTER_CHANNEL_ROOM = 0x5F;
    private static final int OUST_FROM_CHANNEL_ROOM = 0x60;
    private static final int DISMISS_CHANNEL_ROOM = 0x61;
    private static final int LEAVE_CHANNEL_ROOM = 0x62;
    private static final int LIST_CHANNEL_LEADERS = 0x64;
    private static final int MANAGE_PARTY_ROOM = 0x80;
    private static final int ENTER_PARTY_ROOM = 0x81;
    private static final int DISMISS_PARTY_ROOM = 0x0A;
    private static final int LEAVE_PARTY_ROOM = 0x0B;
    private static final int OUST_FROM_PARTY_ROOM = 0x09;
    private static final int INVITE_TO_PARTY_ROOM = 0x2F;
    private static final int ANSWER_PARTY_ROOM_INVITATION = 0x30;
    private static final int PARTY_SEEKERS = 0x31;
    private static final int STOP_SEEKING_PARTY = 0x25;
    private static final int INVITE_TO_CHANNEL = 0x06;
    private static final int ANSWER_CHANNEL_INVITATION = 0x07;
    private static final int DISMISS_FROM_CHANNEL = 0x08;
    private static final int SHOW_PARTY_OF_CHANNEL = 0x2D;
    private static final int REQUEST_MAGIC_SKILL_USE = 0x39;
    private static final int REQUEST_EX_MAGIC_SKILL_USE_GROUND = 0x44;
    private static final int REQUEST_DISPEL = 0x4B;
    private static final int REQUEST_ITEM_LINK = 0x1E;
    private static final int REQUEST_SAVE_INVENTORY_ORDER = 0x24;
    private static final int REQUEST_QUEST_ABORT = 0x63;
    private static final int REQUEST_SHORTCUT_DEL = 0x3F;
    private static final int REQUEST_MAKE_MACRO = 0xCD;
    private static final int REQUEST_DELETE_MACRO = 0xCE;
    private static final int REQUEST_TARGET_CANCEL = 0x48;
    private static final int REQUEST_RESTART_POINT = 0x7D;
    /** The same request as {@link GameClientOpcode#ATTACK_REQUEST}, from another place of the client. */
    private static final int ATTACK = 0x01;

    private static final int DLG_ANSWER = 0xC6;

    private static final int REQUEST_TUTORIAL_LINK_HTML = 0x85;
    private static final int REQUEST_TUTORIAL_PASS_CMD_TO_SERVER = 0x86;
    private static final int REQUEST_GOTO_LOBBY = 0x36;
    private static final int OPEN_MAP = 0x6C;
    private static final int CURSED_WEAPON_LIST = 0x2A;
    private static final int CURSED_WEAPON_LOCATION = 0x2B;
    private static final int CASTLES = 0x3C;
    private static final int FORTRESSES = 0x3D;
    private static final int CLAN_HALLS = 0x3E;
    private static final int FORTRESS_MAP = 0x48;
    private static final int SEEDS = 0x63;
    private static final int REQUEST_BUY_ITEM = 0x40;
    private static final int MULTI_SELL_CHOOSE = 0xB0;
    private static final int REQUEST_SELL_ITEM = 0x37;
    private static final int REQUEST_REFUND_ITEM = 0x75;
    private static final int TRADE_REQUEST = 0x1A;
    private static final int ADD_TRADE_ITEM = 0x1B;
    private static final int TRADE_DONE = 0x1C;
    private static final int ANSWER_TRADE_REQUEST = 0x55;
    private static final int REQUEST_ITEM_LIST = 0x14;
    private static final int REQUEST_UN_EQUIP_ITEM = 0x16;
    private static final int REQUEST_DROP_ITEM = 0x17;
    private static final int USE_ITEM = 0x19;
    private static final int REQUEST_ENCHANT_ITEM = 0x5F;
    private static final int PUT_ENCHANT_ITEM = 0x4C;
    private static final int PUT_ENCHANT_SUPPORT = 0x4D;
    private static final int SENDABLE_FREIGHT = 0xA7;
    private static final int SEND_FREIGHT = 0xA8;
    private static final int DRAW_HENNA = 0x6F;
    private static final int DRAWN_HENNAS = 0x70;
    private static final int PREVIEW_HENNA_ERASURE = 0x71;
    private static final int ERASE_HENNA = 0x72;
    private static final int HENNA_OFFERS = 0xC3;
    private static final int PREVIEW_HENNA = 0xC4;
    private static final int CANCEL_ENCHANT = 0x4E;
    private static final int ENCHANT_ATTRIBUTE = 0x35;
    private static final int SKILL_ENCHANTS = 0x0E;
    private static final int ENCHANT_SKILL = 0x0F;
    private static final int ENCHANT_SKILL_SAFE = 0x32;
    private static final int UNTRAIN_SKILL = 0x33;
    private static final int CHANGE_SKILL_ROUTE = 0x34;
    private static final int SKILL_ENCHANT_PRICE = 0x46;
    private static final int PLACE_ITEM_TO_AUGMENT = 0x26;
    private static final int PLACE_LIFE_STONE = 0x27;
    private static final int PLACE_GEMSTONES = 0x28;
    private static final int ROLL_AUGMENTATION = 0x41;
    private static final int PLACE_ITEM_FOR_REMOVAL = 0x42;
    private static final int REMOVE_AUGMENTATION = 0x43;
    private static final int REMOVE_ATTRIBUTE = 0x23;
    private static final int REQUEST_DESTROY_ITEM = 0x60;
    private static final int REQUEST_AUTO_SOULSHOT = 0x0D;
    private static final int SEND_WARE_HOUSE_DEPOSIT_LIST = 0x3B;
    private static final int SEND_WARE_HOUSE_WITH_DRAW_LIST = 0x3C;
    private static final int REQUEST_PRIVATE_STORE_MANAGE_SELL = 0x30;
    private static final int SET_PRIVATE_STORE_LIST_SELL = 0x31;
    private static final int REQUEST_PRIVATE_STORE_BUY = 0x83;
    private static final int REQUEST_PRIVATE_STORE_QUIT_SELL = 0x96;
    private static final int SET_PRIVATE_STORE_MSG_SELL = 0x97;
    private static final int REQUEST_PRIVATE_STORE_MANAGE_BUY = 0x99;
    private static final int SET_PRIVATE_STORE_LIST_BUY = 0x9A;
    private static final int REQUEST_PRIVATE_STORE_QUIT_BUY = 0x9C;
    private static final int SET_PRIVATE_STORE_MSG_BUY = 0x9D;
    private static final int SET_PRIVATE_STORE_WHOLE_MSG = 0x4A;
    private static final int REQUEST_PRIVATE_STORE_SELL = 0x9F;
    private static final int BOOKMARK = 0x51;
    private static final int ANSWER_COUPLE_ACTION = 0x7A;
    private static final int REQUEST_ACTION_USE = 0x56;
    private static final int BOARD_BOAT = 0x53;
    private static final int LEAVE_BOAT = 0x54;
    private static final int WALK_ON_BOAT = 0x75;
    private static final int STOP_ON_BOAT = 0x76;
    private static final int WALK_ON_AIRSHIP = 0x20;
    private static final int STEER_AIRSHIP = 0x38;
    private static final InboundDecoder PING_ANSWER = (frame, connection) -> OpcodeTable.CONSUMED;
    // A chat line reaches every player around, a bypass runs a script, a trade or store packet moves items: ten packets
    // of the rate limit each. A step, a position or an order goes to everybody around and costs two: the client sends
    // some twenty steps a second while an arrow key is held.
    private static final int COSTLY = 9;
    private static final int SHOWN = 1;

    private P267Inbound() {}

    static OpcodeTable build() {
        final OpcodeTable.Builder table = OpcodeTable.builder(EX_PREFIX);
        commands(table);
        // The client's answer to NetPing only proves the connection alive; any read already resets the idle timer.
        table.route(NET_PING_ANSWER, RouteKind.CONNECTION, PING_ANSWER);
        for (ClientPackets packet : ClientPackets.values()) {
            final RouteKind kind = packet.implemented() ? RouteKind.LEGACY : RouteKind.IGNORE;
            final InboundDecoder decoder =
                    packet.implemented() ? legacy(packet::newPacket) : unimplemented(packet.name());
            if (packet.getContext() == GameContext.LOGIN) {
                throw new IllegalStateException(
                        packet + ": only the Authenticate command is read before authentication");
            }
            table.route(packet.getPacketId(), kind, decoder);
        }
        for (ExClientPackets packet : ExClientPackets.values()) {
            if (packet.getContext() == GameContext.LOGIN) {
                throw new IllegalStateException(packet + ": an extended packet is never read before authentication");
            }
            if (packet.implemented()) {
                table.exRoute(packet.getPacketId(), RouteKind.LEGACY, legacy(packet::newPacket));
            } else {
                table.exRoute(packet.getPacketId(), RouteKind.IGNORE, unimplemented(packet.name()));
            }
        }
        map(table);
        vehicles(table);
        recipes(table);
        matching(table);
        channelRooms(table);
        commandChannel(table);
        costs(table);
        return table.build();
    }

    private static void costs(OpcodeTable.Builder table) {
        table.extraCost(GameClientOpcode.SAY2.opcode(), COSTLY);
        table.extraCost(REQUEST_BYPASS, COSTLY);
        for (int shown : new int[] {
            GameClientOpcode.MOVE_TO_LOCATION.opcode(),
            GameClientOpcode.VALIDATE_POSITION.opcode(),
            REQUEST_ACTION_USE,
            BOARD_BOAT,
            LEAVE_BOAT,
            WALK_ON_BOAT
        }) {
            table.extraCost(shown, SHOWN);
        }
        for (int deal : new int[] {
            TRADE_REQUEST,
            ADD_TRADE_ITEM,
            TRADE_DONE,
            ANSWER_TRADE_REQUEST,
            REQUEST_PRIVATE_STORE_MANAGE_SELL,
            SET_PRIVATE_STORE_LIST_SELL,
            REQUEST_PRIVATE_STORE_BUY,
            REQUEST_PRIVATE_STORE_QUIT_SELL,
            SET_PRIVATE_STORE_MSG_SELL,
            REQUEST_PRIVATE_STORE_MANAGE_BUY,
            SET_PRIVATE_STORE_LIST_BUY,
            REQUEST_PRIVATE_STORE_QUIT_BUY,
            SET_PRIVATE_STORE_MSG_BUY,
            REQUEST_PRIVATE_STORE_SELL,
            MULTI_SELL_CHOOSE
        }) {
            table.extraCost(deal, COSTLY);
        }
        table.exExtraCost(SET_PRIVATE_STORE_WHOLE_MSG, COSTLY);
        table.exExtraCost(REQUEST_SAVE_INVENTORY_ORDER, COSTLY);
        table.extraCosts(CommandCosts.EXTRA);
    }

    /** What the map of the client asks for. */
    private static void map(OpcodeTable.Builder table) {
        table.command(OPEN_MAP, OpenMap.class, SevenSignsDecoders::openMap);
        table.exCommand(CURSED_WEAPON_LIST, ListCursedWeapons.class, CursedWeaponDecoders::list);
        table.exCommand(CURSED_WEAPON_LOCATION, LocateCursedWeapons.class, CursedWeaponDecoders::locate);
        table.exCommand(CASTLES, ShowCastles.class, ResidenceDecoders::castles);
        table.exCommand(FORTRESSES, ShowFortresses.class, ResidenceDecoders::fortresses);
        table.exCommand(CLAN_HALLS, ShowClanHalls.class, ResidenceDecoders::clanHalls);
        table.exCommand(FORTRESS_MAP, ShowFortressMap.class, ResidenceDecoders::fortressMap);
        table.exCommand(SEEDS, ShowSeeds.class, ResidenceDecoders::seeds);
    }

    private static void vehicles(OpcodeTable.Builder table) {
        table.command(BOARD_BOAT, BoardBoat.class, VehicleDecoders::board);
        table.command(LEAVE_BOAT, LeaveBoat.class, VehicleDecoders::leave);
        table.command(WALK_ON_BOAT, WalkOnBoat.class, VehicleDecoders::walkOnBoat);
        table.command(STOP_ON_BOAT, StopOnBoat.class, VehicleDecoders::stopOnBoat);
        table.exCommand(WALK_ON_AIRSHIP, WalkOnAirship.class, VehicleDecoders::walkOnAirship);
        table.exCommand(STEER_AIRSHIP, SteerAirship.class, VehicleDecoders::steer);
    }

    private static void recipes(OpcodeTable.Builder table) {
        table.command(OPEN_RECIPE_BOOK, OpenRecipeBook.class, RecipeDecoders::openBook);
        table.command(FORGET_RECIPE, ForgetRecipe.class, RecipeDecoders::forget);
        table.command(SHOW_CRAFT, ShowCraft.class, RecipeDecoders::showCraft);
        table.command(CRAFT_ITEM, CraftItem.class, RecipeDecoders::craft);
        table.command(SET_WORKSHOP_TITLE, SetWorkshopTitle.class, RecipeDecoders::title);
        table.command(OPEN_WORKSHOP, OpenWorkshop.class, RecipeDecoders::open);
        table.command(CLOSE_WORKSHOP, CloseStore.class, RecipeDecoders::close);
        table.command(SHOW_WORKSHOP, ShowWorkshop.class, RecipeDecoders::show);
        table.command(SHOW_WORKSHOP_CRAFT, ShowWorkshopCraft.class, RecipeDecoders::showOffer);
        table.command(ORDER_CRAFT, OrderCraft.class, RecipeDecoders::order);
        table.extraCost(OPEN_WORKSHOP, COSTLY);
    }

    private static void commands(OpcodeTable.Builder table) {
        table.preAuthCommand(GameClientOpcode.LOGIN.opcode(), Authenticate.class, LoginDecoders::authLogin);
        table.command(
                GameClientOpcode.CHARACTER_SELECT.opcode(), SelectCharacter.class, CharacterDecoders::characterSelect);
        table.command(
                GameClientOpcode.CHARACTER_CREATE.opcode(), CreateCharacter.class, CharacterDecoders::characterCreate);
        table.command(
                GameClientOpcode.CHARACTER_DELETE.opcode(), DeleteCharacter.class, CharacterDecoders::characterDelete);
        table.command(
                GameClientOpcode.RESTORE_CHARACTER.opcode(),
                RestoreCharacter.class,
                CharacterDecoders::characterRestore);
        table.command(GameClientOpcode.RESTART.opcode(), Restart.class, CharacterDecoders::restart);
        table.command(LOGOUT, Logout.class, CharacterDecoders::logout);
        table.command(GameClientOpcode.ENTER_WORLD.opcode(), EnterWorld.class, CharacterDecoders::enterWorld);
        table.command(GameClientOpcode.MOVE_TO_LOCATION.opcode(), MoveTo.class, MovementDecoders::moveToLocation);
        table.command(
                GameClientOpcode.VALIDATE_POSITION.opcode(), ReportPosition.class, MovementDecoders::validatePosition);
        table.command(
                GameClientOpcode.CAN_NOT_MOVE_ANYMORE.opcode(), MoveBlocked.class, MovementDecoders::cannotMoveAnymore);
        table.command(GameClientOpcode.APPEARING.opcode(), CompleteTeleport.class, MovementDecoders::appearing);
        table.command(START_ROTATING, StartTurn.class, MovementDecoders::startTurn);
        table.command(FINISH_ROTATING, EndTurn.class, MovementDecoders::endTurn);
        table.command(GameClientOpcode.SAY2.opcode(), SendChat.class, ChatDecoders::say2);
        table.command(CSnoopQuit.OPCODE, StopSnooping.class, ChatDecoders::snoopQuit);
        table.command(BYPASS_USER_CMD, RunUserCommand.class, ChatDecoders::userCommand);
        table.command(GameClientOpcode.ACTION.opcode(), ClickObject.class, ActionDecoders::action);
        table.command(REQUEST_ACTION_USE, Command.class, ActionDecoders::use);
        table.exCommand(RECOMMEND, Recommend.class, ActionDecoders::recommend);
        table.command(REQUEST_TARGET_CANCEL, ClearTarget.class, ActionDecoders::targetCancel);
        table.exCommand(ANSWER_COUPLE_ACTION, AnswerCoupleGesture.class, ActionDecoders::answerCouple);
        table.command(REQUEST_RESTART_POINT, ReturnToRestartPoint.class, CombatDecoders::restartPoint);
        table.command(ATTACK, AttackTarget.class, CombatDecoders::attack);
        table.command(DLG_ANSWER, AnswerQuestion.class, QuestionDecoders::answer);
        table.command(GameClientOpcode.ATTACK_REQUEST.opcode(), AttackTarget.class, CombatDecoders::attack);
        table.command(REQUEST_QUEST_LIST, ShowQuestLog.class, QuestDecoders::questList);
        table.command(REQUEST_SKILL_LIST, ShowSkills.class, (frame, connection) -> ShowSkills.INSTANCE);
        table.command(REQUEST_SKILL_COOL_TIME, ShowCooldowns.class, (frame, connection) -> ShowCooldowns.INSTANCE);
        table.command(REQUEST_QUEST_ABORT, AbandonQuest.class, QuestDecoders::abort);
        table.command(REQUEST_SHORTCUT_REG, PlaceShortcut.class, ShortcutDecoders::register);
        table.command(REQUEST_SHORTCUT_DEL, RemoveShortcut.class, ShortcutDecoders::remove);
        table.command(REQUEST_MAKE_MACRO, SaveMacro.class, ShortcutDecoders::makeMacro);
        table.command(REQUEST_DELETE_MACRO, DeleteMacro.class, ShortcutDecoders::deleteMacro);
        table.command(REQUEST_LINK_HTML, FollowLink.class, HtmlDecoders::link);
        table.command(REQUEST_BYPASS, FollowLink.class, HtmlDecoders::bypass);
        table.command(REQUEST_TUTORIAL_LINK_HTML, FollowTutorialLink.class, HtmlDecoders::tutorialLink);
        table.command(REQUEST_TUTORIAL_PASS_CMD_TO_SERVER, FollowTutorialLink.class, HtmlDecoders::tutorialBypass);
        table.command(REQUEST_ITEM_LIST, ShowInventory.class, InventoryDecoders::list);
        table.command(REQUEST_UN_EQUIP_ITEM, TakeOffItem.class, InventoryDecoders::unequip);
        table.command(REQUEST_DROP_ITEM, DropItem.class, InventoryDecoders::drop);
        table.command(USE_ITEM, UseItem.class, InventoryDecoders::use);
        table.command(REQUEST_ENCHANT_ITEM, EnchantItem.class, EnchantDecoders::enchant);
        table.exCommand(PUT_ENCHANT_ITEM, PutEnchantItem.class, EnchantDecoders::putItem);
        table.exCommand(PUT_ENCHANT_SUPPORT, PutEnchantSupport.class, EnchantDecoders::putSupport);
        table.exCommand(CANCEL_ENCHANT, CancelEnchant.class, EnchantDecoders::cancel);
        table.exCommand(ENCHANT_ATTRIBUTE, EnchantAttribute.class, EnchantDecoders::attribute);
        table.exCommand(SKILL_ENCHANTS, ShowSkillEnchants.class, EnchantDecoders::skillEnchants);
        table.exCommand(SKILL_ENCHANT_PRICE, ShowSkillEnchantPrice.class, EnchantDecoders::skillEnchantPrice);
        table.exCommand(ENCHANT_SKILL, EnchantSkill.class, EnchantDecoders.enchantSkill(SkillEnchantKind.NORMAL));
        table.exCommand(ENCHANT_SKILL_SAFE, EnchantSkill.class, EnchantDecoders.enchantSkill(SkillEnchantKind.SAFE));
        table.exCommand(UNTRAIN_SKILL, EnchantSkill.class, EnchantDecoders.enchantSkill(SkillEnchantKind.UNTRAIN));
        table.exCommand(
                CHANGE_SKILL_ROUTE, EnchantSkill.class, EnchantDecoders.enchantSkill(SkillEnchantKind.ROUTE_CHANGE));
        table.exCommand(PLACE_ITEM_TO_AUGMENT, PlaceItemToAugment.class, AugmentationDecoders::placeItem);
        table.exCommand(PLACE_LIFE_STONE, PlaceLifeStone.class, AugmentationDecoders::placeStone);
        table.exCommand(PLACE_GEMSTONES, PlaceGemstones.class, AugmentationDecoders::placeGemstones);
        table.exCommand(ROLL_AUGMENTATION, RollAugmentation.class, AugmentationDecoders::roll);
        table.exCommand(PLACE_ITEM_FOR_REMOVAL, PlaceItemForRemoval.class, AugmentationDecoders::placeForRemoval);
        table.exCommand(REMOVE_AUGMENTATION, RemoveAugmentation.class, AugmentationDecoders::remove);
        table.exCommand(REMOVE_ATTRIBUTE, RemoveAttribute.class, EnchantDecoders::removeAttribute);
        table.command(HENNA_OFFERS, ShowHennaOffers.class, HennaDecoders::offers);
        table.command(PREVIEW_HENNA, PreviewHenna.class, HennaDecoders::preview);
        table.command(DRAW_HENNA, DrawHenna.class, HennaDecoders::draw);
        table.command(DRAWN_HENNAS, ShowDrawnHennas.class, HennaDecoders::drawn);
        table.command(PREVIEW_HENNA_ERASURE, PreviewHennaErasure.class, HennaDecoders::previewErasure);
        table.command(ERASE_HENNA, EraseHenna.class, HennaDecoders::erase);
        table.command(REQUEST_DESTROY_ITEM, DestroyItem.class, InventoryDecoders::destroy);
        table.exCommand(REQUEST_AUTO_SOULSHOT, SwitchAutoShots.class, InventoryDecoders::autoSoulShot);
        table.exCommand(REQUEST_SAVE_INVENTORY_ORDER, ArrangeInventory.class, InventoryDecoders::arrange);
        table.exCommand(REQUEST_ITEM_LINK, ShowLinkedItem.class, InventoryDecoders::linkedItem);
        table.command(REQUEST_GIVE_ITEM_TO_PET, GiveToPet.class, PetDecoders::give);
        table.command(REQUEST_GET_ITEM_FROM_PET, TakeFromPet.class, PetDecoders::take);
        table.command(REQUEST_PET_USE_ITEM, UsePetItem.class, PetDecoders::use);
        table.command(REQUEST_PET_GET_ITEM, SendPetToPickUp.class, PetDecoders::pickUp);
        table.command(NAME_PET, NamePet.class, PetDecoders::name);
        table.exCommand(CHANGE_BLOCK_CHECKER_ENTRY, ChangeBlockCheckerEntry.class, MinigameDecoders::changeEntry);
        table.exCommand(VOTE_FOR_BLOCK_CHECKER, VoteForBlockChecker.class, MinigameDecoders::vote);
        table.exCommand(BID_IN_ITEM_AUCTION, BidInItemAuction.class, MallDecoders::bid);
        table.exCommand(SHOW_ITEM_AUCTION, ShowItemAuction.class, MallDecoders::auction);
        table.exCommand(SHOW_GAME_POINTS, ShowGamePoints.class, MallDecoders::points);
        table.exCommand(SHOW_MALL_PRODUCTS, ShowMallProducts.class, MallDecoders::products);
        table.exCommand(SHOW_MALL_PRODUCT, ShowMallProduct.class, MallDecoders::product);
        table.exCommand(BUY_MALL_PRODUCT, BuyMallProduct.class, MallDecoders::buy);
        table.exCommand(SHOW_RECENT_MALL_PRODUCTS, ShowRecentMallProducts.class, MallDecoders::recent);
        table.exCommand(ADD_MAIL_CONTACT, AddMailContact.class, AccountDecoders::addContact);
        table.exCommand(REMOVE_MAIL_CONTACT, RemoveMailContact.class, AccountDecoders::removeContact);
        table.exCommand(SHOW_MAIL_CONTACTS, ShowMailContacts.class, AccountDecoders::contacts);
        table.exCommand(SHOW_MAIL_FRIENDS, ShowMailFriends.class, AccountDecoders::mailFriends);
        table.exCommand(LOAD_KEY_MAPPING, LoadKeyMapping.class, ShortcutDecoders::loadKeyMapping);
        table.exCommand(SAVE_KEY_MAPPING, SaveKeyMapping.class, ShortcutDecoders::saveKeyMapping);
        table.exCommand(SHOW_EVENT_RANKING, ShowEventRanking.class, MinigameDecoders::ranking);
        table.exCommand(BOOKMARK, Command.class, BookmarkDecoders::bookmark);
        // What was sold or bought is not in the inventory the client shows until it asks.
        table.exCommand(CLOSE_SHOP, ShowInventory.class, InventoryDecoders::list);
        table.command(INSPECT_PLAYER, InspectPlayer.class, AdminDecoders::inspect);
        table.command(RESEND_SURROUNDINGS, ResendSurroundings.class, AccountDecoders::surroundings);
        table.command(LIST_STARTING_CLASSES, ListStartingClasses.class, AccountDecoders::startingClasses);
        table.exCommand(LIST_MANOR_CASTLES, ListManorCastles.class, ManorDecoders::castles);
        table.exCommand(RECOLOR_TITLE, RecolorTitle.class, AccountDecoders::recolorTitle);
        table.exCommand(RESET_TITLE, ResetTitle.class, AccountDecoders::resetTitle);
        table.exCommand(TAKE_PREMIUM_ITEM, TakePremiumItem.class, AccountDecoders::takePremiumItem);
        table.command(SHOW_SEVEN_SIGNS, ShowSevenSigns.class, RecordDecoders::sevenSigns);
        table.exCommand(SHOW_RAID_POINTS, ShowRaidPoints.class, RecordDecoders::raidPoints);
        table.exCommand(SHOW_FISHING_RANKING, ShowFishingRanking.class, RecordDecoders::fishing);
        table.command(BUY_SEEDS, BuySeeds.class, ManorDecoders::buySeeds);
        table.exCommand(SELL_CROPS, SellCrops.class, ManorDecoders::sellCrops);
        table.exCommand(PLAN_SEEDS, PlanSeeds.class, ManorDecoders::planSeeds);
        table.exCommand(PLAN_CROPS, PlanCrops.class, ManorDecoders::planCrops);
        table.command(LEAVE_OBSERVATION, LeaveObservation.class, OlympiadDecoders::leaveObservation);
        table.exCommand(SET_HERO_WORDS, SetHeroWords.class, OlympiadDecoders::heroWords);
        table.exCommand(LEAVE_OLYMPIAD_MATCH, LeaveOlympiadMatch.class, OlympiadDecoders::leaveMatch);
        table.exCommand(OLYMPIAD_MATCHES, ShowOlympiadMatches.class, OlympiadDecoders::matches);
        table.exCommand(REFRESH_OLYMPIAD_MATCHES, ShowOlympiadMatches.class, OlympiadDecoders::matches);
        table.exCommand(ASK_SECONDARY_PASSWORD, AskSecondaryPassword.class, SecondaryPasswordDecoders::ask);
        table.exCommand(ENTER_SECONDARY_PASSWORD, EnterSecondaryPassword.class, SecondaryPasswordDecoders::enter);
        table.exCommand(SET_SECONDARY_PASSWORD, SetSecondaryPassword.class, SecondaryPasswordDecoders::set);
        table.command(SHOW_SIEGE_ATTACKERS, ShowSiegeAttackers.class, SiegeDecoders::attackers);
        table.command(SHOW_SIEGE_DEFENDERS, ShowSiegeDefenders.class, SiegeDecoders::defenders);
        table.command(CHANGE_SIEGE_ENTRY, ChangeSiegeEntry.class, SiegeDecoders::changeEntry);
        table.command(DECIDE_SIEGE_DEFENDER, DecideSiegeDefender.class, SiegeDecoders::decideDefender);
        table.command(CHOOSE_SIEGE_TIME, ChooseSiegeTime.class, SiegeDecoders::chooseTime);
        table.exCommand(SHOW_FORTRESS_SIEGES, ShowFortressSieges.class, SiegeDecoders::fortresses);
        table.exCommand(CHANGE_TERRITORY_WAR_ENTRY, ChangeTerritoryWarEntry.class, TerritoryDecoders::changeEntry);
        table.exCommand(SHOW_TERRITORIES, ShowTerritories.class, TerritoryDecoders::show);
        table.exCommand(CHALLENGE_TO_DUEL, ChallengeToDuel.class, DuelDecoders::challenge);
        table.exCommand(ANSWER_DUEL_CHALLENGE, AnswerDuelChallenge.class, DuelDecoders::answer);
        table.exCommand(SURRENDER_DUEL, SurrenderDuel.class, DuelDecoders::surrender);
        table.exCommand(END_MOVIE, EndMovie.class, MovieDecoders::end);
        table.command(SUBMIT_PETITION, SubmitPetition.class, PetitionDecoders::submit);
        table.command(CANCEL_PETITION, CancelPetition.class, PetitionDecoders::cancel);
        table.command(RATE_PETITION, RatePetition.class, PetitionDecoders::rate);
        table.command(LIST_GAME_MASTERS, ListGameMasters.class, PetitionDecoders::listGameMasters);
        table.command(OPEN_BOARD, OpenBoard.class, BoardDecoders::open);
        table.command(WRITE_ON_BOARD, WriteOnBoard.class, BoardDecoders::write);
        table.command(PRESS_TUTORIAL_MARK, PressTutorialMark.class, QuestDecoders::pressMark);
        table.command(REPORT_TUTORIAL_EVENT, ReportTutorialEvent.class, QuestDecoders::reportEvent);
        table.command(CRYSTALLIZE_ITEM, CrystallizeItem.class, InventoryDecoders::crystallize);
        table.command(SENDABLE_FREIGHT, ShowSendableFreight.class, FreightDecoders::sendable);
        table.command(SEND_FREIGHT, SendFreight.class, FreightDecoders::send);
        table.command(SEND_WARE_HOUSE_DEPOSIT_LIST, DepositItems.class, WarehouseDecoders::deposit);
        table.command(SEND_WARE_HOUSE_WITH_DRAW_LIST, WithdrawItems.class, WarehouseDecoders::withdraw);
        table.command(REQUEST_PRIVATE_STORE_BUY, BuyFromStore.class, StoreDecoders::buy);
        table.command(REQUEST_PRIVATE_STORE_SELL, SellToStore.class, StoreDecoders::sell);
        table.command(SET_PRIVATE_STORE_LIST_SELL, OpenSellStore.class, StoreDecoders::openSelling);
        table.command(SET_PRIVATE_STORE_LIST_BUY, OpenBuyStore.class, StoreDecoders::openBuying);
        table.command(REQUEST_PRIVATE_STORE_MANAGE_BUY, EditBuyList.class, StoreDecoders::editBuyList);
        table.command(REQUEST_PRIVATE_STORE_QUIT_SELL, CloseStore.class, StoreDecoders::close);
        table.command(REQUEST_PRIVATE_STORE_QUIT_BUY, CloseStore.class, StoreDecoders::close);
        table.command(SET_PRIVATE_STORE_MSG_SELL, WriteSign.class, StoreDecoders::signOfSelling);
        table.command(SET_PRIVATE_STORE_MSG_BUY, WriteSign.class, StoreDecoders::signOfBuying);
        table.exCommand(SET_PRIVATE_STORE_WHOLE_MSG, WriteSign.class, StoreDecoders::signOfPackage);
        table.command(REQUEST_MAGIC_SKILL_USE, UseSkill.class, SkillDecoders::use);
        table.exCommand(REQUEST_EX_MAGIC_SKILL_USE_GROUND, UseSkill.class, SkillDecoders::useOnTheGround);
        table.exCommand(REQUEST_DISPEL, DispelAbnormal.class, SkillDecoders::dispel);
        table.command(REQUEST_ACQUIRE_SKILL_INFO, AskSkillToLearn.class, SkillDecoders::askToLearn);
        table.command(REQUEST_ACQUIRE_SKILL, LearnSkill.class, SkillDecoders::learn);
        table.command(REQUEST_PLEDGE_INFO, AskClanName.class, ClanDecoders::name);
        table.command(REQUEST_PLEDGE_CREST, AskCrest.class, ClanDecoders::crest);
        table.command(REQUEST_ALLY_CREST, AskCrest.class, ClanDecoders::allianceCrest);
        table.exCommand(REQUEST_PLEDGE_CREST_LARGE, AskCrest.class, ClanDecoders::largeCrest);
        table.command(REQUEST_SET_PLEDGE_CREST, UploadCrest.class, ClanDecoders::setCrest);
        table.command(REQUEST_SET_ALLY_CREST, UploadCrest.class, ClanDecoders::setAllianceCrest);
        table.exCommand(REQUEST_SET_PLEDGE_CREST_LARGE, UploadCrest.class, ClanDecoders::setLargeCrest);
        table.command(REQUEST_PLEDGE_POWER, ManageRank.class, ClanDecoders::rank);
        table.exCommand(REQUEST_PLEDGE_SET_ACADEMY_MASTER, ChangeSponsor.class, ClanDecoders::sponsor);
        table.exCommand(REQUEST_PLEDGE_POWER_GRADE_LIST, ShowRanks.class, ClanDecoders::ranks);
        table.exCommand(REQUEST_PLEDGE_MEMBER_POWER_INFO, ShowMemberRank.class, ClanDecoders::memberRank);
        table.exCommand(REQUEST_PLEDGE_SET_MEMBER_POWER_GRADE, SetMemberRank.class, ClanDecoders::setMemberRank);
        table.exCommand(REQUEST_PLEDGE_MEMBER_INFO, ShowMember.class, ClanDecoders::member);
        table.exCommand(REQUEST_PLEDGE_REORGANIZE_MEMBER, ExchangeMembers.class, ClanDecoders::exchange);
        table.command(REQUEST_START_PLEDGE_WAR, DeclareWar.class, ClanDecoders::declareWar);
        table.command(REQUEST_STOP_PLEDGE_WAR, EndWar.class, ClanDecoders::stopWar);
        table.command(REQUEST_SURRENDER_PLEDGE_WAR, EndWar.class, ClanDecoders::surrender);
        table.exCommand(REQUEST_PLEDGE_WAR_LIST, ShowWars.class, ClanDecoders::wars);
        table.command(REQUEST_ALLY_INFO, ShowAlliance.class, ClanDecoders::showAlliance);
        table.command(REQUEST_JOIN_ALLY, InviteToAlliance.class, ClanDecoders::inviteToAlliance);
        table.command(REQUEST_ANSWER_JOIN_ALLY, AnswerAllianceInvitation.class, ClanDecoders::answerAlliance);
        table.command(ALLY_LEAVE, LeaveAlliance.class, ClanDecoders::leaveAlliance);
        table.command(ALLY_DISMISS, ExpelFromAlliance.class, ClanDecoders::expelFromAlliance);
        table.command(REQUEST_DISMISS_ALLY, DissolveAlliance.class, ClanDecoders::dissolveAlliance);
        table.command(REQUEST_GIVE_NICK_NAME, ChangeTitle.class, ClanDecoders::title);
        table.command(REQUEST_JOIN_PLEDGE, InviteToClan.class, ClanDecoders::invite);
        table.command(REQUEST_ANSWER_JOIN_PLEDGE, AnswerClanInvitation.class, ClanDecoders::answer);
        table.command(REQUEST_WITHDRAWAL_PLEDGE, LeaveClan.class, ClanDecoders::leave);
        table.command(REQUEST_OUST_PLEDGE_MEMBER, ExpelFromClan.class, ClanDecoders::expel);
        table.command(REQUEST_PLEDGE_MEMBER_LIST, ShowClan.class, ClanDecoders::show);
        table.command(REQUEST_BLOCK, UseBlockList.class, BlockDecoders::block);
        table.command(SEND_BYPASS_BUILD_CMD, UseAdminCommand.class, ChatDecoders::adminCommand);
        table.command(REQUEST_FRIEND_INVITE, InviteFriend.class, FriendDecoders::invite);
        table.command(REQUEST_ANSWER_FRIEND_INVITE, AnswerFriendInvitation.class, FriendDecoders::answer);
        table.command(REQUEST_FRIEND_DEL, EndFriendship.class, FriendDecoders::end);
        table.command(REQUEST_FRIEND_LIST, ListFriends.class, FriendDecoders::list);
        table.command(REQUEST_SEND_FRIEND_MSG, SayToFriend.class, FriendDecoders::say);
        table.command(REQUEST_JOIN_PARTY, InviteToParty.class, PartyDecoders::invite);
        table.command(REQUEST_ANSWER_JOIN_PARTY, AnswerPartyInvitation.class, PartyDecoders::answer);
        table.command(REQUEST_WITH_DRAWAL_PARTY, LeaveParty.class, PartyDecoders::leave);
        table.command(REQUEST_OUST_PARTY_MEMBER, DismissPartyMember.class, PartyDecoders::dismiss);
        table.exCommand(REQUEST_CHANGE_PARTY_LEADER, ChangePartyLeader.class, PartyDecoders::changeLeader);
        table.exCommand(
                REQUEST_PARTY_LOOT_MODIFICATION, ProposePartyDistribution.class, PartyDecoders::proposeDistribution);
        table.exCommand(
                ANSWER_PARTY_LOOT_MODIFICATION, AnswerPartyDistribution.class, PartyDecoders::answerDistribution);
        table.command(MULTI_SELL_CHOOSE, ExchangeByList.class, ShopDecoders::exchange);
        table.command(REQUEST_BUY_ITEM, BuyFromShop.class, ShopDecoders::buy);
        table.command(TRY_ON_ITEMS, TryOnItems.class, TryOnDecoders::tryOn);
        table.command(REQUEST_SELL_ITEM, SellToShop.class, ShopDecoders::sell);
        table.exCommand(REQUEST_REFUND_ITEM, TakeRefund.class, ShopDecoders::refund);
        table.command(TRADE_REQUEST, AskForExchange.class, ExchangeDecoders::request);
        table.command(ANSWER_TRADE_REQUEST, AnswerExchange.class, ExchangeDecoders::answer);
        table.command(ADD_TRADE_ITEM, OfferItem.class, ExchangeDecoders::addItem);
        table.command(TRADE_DONE, ConfirmExchange.class, ExchangeDecoders::done);
        table.exCommand(REQUEST_GOTO_LOBBY, ListCharacters.class, CharacterDecoders::gotoLobby);
        mail(table);
    }

    private static void mail(OpcodeTable.Builder table) {
        table.exCommand(
                GameClientExOpcode.EX_REQUEST_POST_ITEM_LIST.opcode(),
                ListMailableItems.class,
                MailDecoders::postItemList);
        table.exCommand(GameClientExOpcode.EX_SEND_POST.opcode(), SendMail.class, MailDecoders::sendPost);
        table.exCommand(
                GameClientExOpcode.EX_REQUEST_RECEIVED_POST_LIST.opcode(),
                ListReceivedMail.class,
                MailDecoders::receivedPostList);
        table.exCommand(
                GameClientExOpcode.EX_DELETE_RECEIVED_POST.opcode(),
                DeleteReceivedMail.class,
                MailDecoders::deleteReceivedPost);
        table.exCommand(
                GameClientExOpcode.EX_REQUEST_RECEIVED_POST.opcode(),
                OpenReceivedMail.class,
                MailDecoders::receivedPost);
        table.exCommand(
                GameClientExOpcode.EX_RECEIVE_POST.opcode(), ReceiveAttachments.class, MailDecoders::postAttachment);
        table.exCommand(
                GameClientExOpcode.EX_REJECT_POST.opcode(), ReturnMail.class, MailDecoders::rejectPostAttachment);
        table.exCommand(
                GameClientExOpcode.EX_REQUEST_SENT_POST_LIST.opcode(), ListSentMail.class, MailDecoders::sentPostList);
        table.exCommand(
                GameClientExOpcode.EX_DELETE_SENT_POST.opcode(), DeleteSentMail.class, MailDecoders::deleteSentPost);
        table.exCommand(GameClientExOpcode.EX_REQUEST_SENT_POST.opcode(), OpenSentMail.class, MailDecoders::sentPost);
        table.exCommand(
                GameClientExOpcode.EX_CANCEL_SEND_POST.opcode(), CancelMail.class, MailDecoders::cancelPostAttachment);
    }

    private static InboundDecoder legacy(Supplier<? extends ClientPacket> supplier) {
        return (frame, connection) -> {
            final ClientPacket packet = supplier.get();
            packet.decode(connection.client(), frame);
            return packet;
        };
    }

    private static InboundDecoder unimplemented(String name) {
        return (frame, connection) -> {
            if (DevelopmentConfig.DEBUG_UNKNOWN_PACKETS) {
                log.info("[C] unimplemented {}", name);
            }
            return OpcodeTable.IGNORED;
        };
    }

    private static void commandChannel(OpcodeTable.Builder table) {
        table.exCommand(INVITE_TO_CHANNEL, InviteToCommandChannel.class, PartyDecoders::inviteToChannel);
        table.exCommand(ANSWER_CHANNEL_INVITATION, AnswerCommandChannelInvitation.class, PartyDecoders::answerChannel);
        table.exCommand(DISMISS_FROM_CHANNEL, DismissPartyFromChannel.class, PartyDecoders::dismissFromChannel);
        table.exCommand(SHOW_PARTY_OF_CHANNEL, ShowPartyOfChannel.class, PartyDecoders::showPartyOfChannel);
    }

    private static void matching(OpcodeTable.Builder table) {
        table.command(PARTY_ROOMS, ListPartyRooms.class, MatchingDecoders::listRooms);
        table.command(MANAGE_PARTY_ROOM, Command.class, MatchingDecoders::manage);
        table.command(ENTER_PARTY_ROOM, Command.class, MatchingDecoders::enter);
        table.exCommand(DISMISS_PARTY_ROOM, DismissPartyRoom.class, MatchingDecoders::dismiss);
        table.exCommand(LEAVE_PARTY_ROOM, LeavePartyRoom.class, MatchingDecoders::leave);
        table.exCommand(OUST_FROM_PARTY_ROOM, OustFromPartyRoom.class, MatchingDecoders::oust);
        table.exCommand(INVITE_TO_PARTY_ROOM, InviteToPartyRoom.class, MatchingDecoders::invite);
        table.exCommand(ANSWER_PARTY_ROOM_INVITATION, AnswerPartyRoomInvitation.class, MatchingDecoders::answer);
        table.exCommand(PARTY_SEEKERS, ListPartySeekers.class, MatchingDecoders::listSeekers);
        table.exCommand(STOP_SEEKING_PARTY, StopSeekingParty.class, MatchingDecoders::stopSeeking);
        // The server looks through every room, or everybody who seeks a party.
        table.extraCost(PARTY_ROOMS, COSTLY);
        table.extraCost(ENTER_PARTY_ROOM, COSTLY);
        table.exExtraCost(PARTY_SEEKERS, COSTLY);
    }

    private static void channelRooms(OpcodeTable.Builder table) {
        table.exCommand(LIST_CHANNEL_ROOMS, ListChannelRooms.class, ChannelRoomDecoders::list);
        table.exCommand(MANAGE_CHANNEL_ROOM, Command.class, ChannelRoomDecoders::manage);
        table.exCommand(ENTER_CHANNEL_ROOM, EnterChannelRoom.class, ChannelRoomDecoders::enter);
        table.exCommand(OUST_FROM_CHANNEL_ROOM, OustFromChannelRoom.class, ChannelRoomDecoders::oust);
        table.exCommand(DISMISS_CHANNEL_ROOM, DismissChannelRoom.class, ChannelRoomDecoders::dismiss);
        table.exCommand(LEAVE_CHANNEL_ROOM, LeaveChannelRoom.class, ChannelRoomDecoders::leave);
        table.exCommand(LIST_CHANNEL_LEADERS, ListChannelLeaders.class, ChannelRoomDecoders::listLeaders);
    }
}
