/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p557;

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
import app.l2nx.highfive.action.command.SelectTarget;
import app.l2nx.highfive.admin.command.InspectPlayer;
import app.l2nx.highfive.admin.command.UseAdminCommand;
import app.l2nx.highfive.augmentation.command.ApplyAugmentation;
import app.l2nx.highfive.augmentation.command.PlaceGemstones;
import app.l2nx.highfive.augmentation.command.PlaceItemForRemoval;
import app.l2nx.highfive.augmentation.command.PlaceItemToAugment;
import app.l2nx.highfive.augmentation.command.PlaceLifeStone;
import app.l2nx.highfive.augmentation.command.RemoveAugmentation;
import app.l2nx.highfive.augmentation.command.RollAugmentation;
import app.l2nx.highfive.block.command.UseBlockList;
import app.l2nx.highfive.character.command.AnswerCoupleGesture;
import app.l2nx.highfive.character.command.CheckCharacterName;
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
import app.l2nx.highfive.cursedweapon.command.ListCursedWeapons;
import app.l2nx.highfive.cursedweapon.command.LocateCursedWeapons;
import app.l2nx.highfive.duel.command.AnswerDuelChallenge;
import app.l2nx.highfive.duel.command.ChallengeToDuel;
import app.l2nx.highfive.duel.command.SurrenderDuel;
import app.l2nx.highfive.enchant.command.CancelEnchant;
import app.l2nx.highfive.enchant.command.EnchantAttribute;
import app.l2nx.highfive.enchant.command.EnchantItem;
import app.l2nx.highfive.enchant.command.EnchantSkill;
import app.l2nx.highfive.enchant.command.PutEnchantItem;
import app.l2nx.highfive.enchant.command.PutEnchantScroll;
import app.l2nx.highfive.enchant.command.PutEnchantSupport;
import app.l2nx.highfive.enchant.command.RemoveAttribute;
import app.l2nx.highfive.enchant.command.ShowSkillEnchantPrice;
import app.l2nx.highfive.enchant.command.ShowSkillEnchants;
import app.l2nx.highfive.enchant.command.TakeEnchantSupportOut;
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
import app.l2nx.highfive.friend.command.ShowFriends;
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
import app.l2nx.highfive.matching.command.AnnouncePartyRoom;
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
import app.l2nx.highfive.network.protocol.p557.decoder.ActionDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.AugmentationDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.BlockDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.CharacterDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.ChatDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.ClanDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.CombatDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.CursedWeaponDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.EnchantDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.ExchangeDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.FreightDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.FriendDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.HennaDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.HtmlDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.InventoryDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.LoginDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.MailDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.MatchingDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.MovementDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.PartyDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.PetDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.QuestDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.QuestionDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.RecipeDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.ReflectionDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.ResidenceDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.SevenSignsDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.ShopDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.ShortcutDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.SkillDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.StoreDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.WarehouseDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.WorldDecoders;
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
import app.l2nx.highfive.reflection.command.ShowReentryLocks;
import app.l2nx.highfive.replication.command.ResendSurroundings;
import app.l2nx.highfive.residence.command.ShowCastles;
import app.l2nx.highfive.residence.command.ShowClanHalls;
import app.l2nx.highfive.residence.command.ShowFortressMap;
import app.l2nx.highfive.residence.command.ShowFortresses;
import app.l2nx.highfive.residence.command.ShowSeeds;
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
import app.l2nx.protocol.game.p557.clientpackets.GameClientExOpcode;
import app.l2nx.protocol.game.p557.clientpackets.GameClientOpcode;
import app.l2nx.protocol.game.p557.wire.CAcquireSkillInfo;
import app.l2nx.protocol.game.p557.wire.CAllianceCrest;
import app.l2nx.protocol.game.p557.wire.CAnswerJoinAlliance;
import app.l2nx.protocol.game.p557.wire.CAnswerJoinParty;
import app.l2nx.protocol.game.p557.wire.CAnswerJoinPledge;
import app.l2nx.protocol.game.p557.wire.CAttack;
import app.l2nx.protocol.game.p557.wire.CBlockPacket;
import app.l2nx.protocol.game.p557.wire.CBuilderCommand;
import app.l2nx.protocol.game.p557.wire.CBuyList;
import app.l2nx.protocol.game.p557.wire.CCanNotMoveAnymore;
import app.l2nx.protocol.game.p557.wire.CCharacterCreate;
import app.l2nx.protocol.game.p557.wire.CCharacterDelete;
import app.l2nx.protocol.game.p557.wire.CDelShortcut;
import app.l2nx.protocol.game.p557.wire.CDeleteMacro;
import app.l2nx.protocol.game.p557.wire.CDestroyItem;
import app.l2nx.protocol.game.p557.wire.CDestroyQuest;
import app.l2nx.protocol.game.p557.wire.CDlgAnswer;
import app.l2nx.protocol.game.p557.wire.CDropItem;
import app.l2nx.protocol.game.p557.wire.CExAddEnchantScrollItem;
import app.l2nx.protocol.game.p557.wire.CExAutoSoulshot;
import app.l2nx.protocol.game.p557.wire.CExCharacterBack;
import app.l2nx.protocol.game.p557.wire.CExCheckCharName;
import app.l2nx.protocol.game.p557.wire.CExDispel;
import app.l2nx.protocol.game.p557.wire.CExEnchantSkill;
import app.l2nx.protocol.game.p557.wire.CExEnchantSkillInfo;
import app.l2nx.protocol.game.p557.wire.CExHandOverPartyMaster;
import app.l2nx.protocol.game.p557.wire.CExMagicSkillUseGround;
import app.l2nx.protocol.game.p557.wire.CExPartyLootingModify;
import app.l2nx.protocol.game.p557.wire.CExPartyLootingModifyAgreement;
import app.l2nx.protocol.game.p557.wire.CExPutVariationFee;
import app.l2nx.protocol.game.p557.wire.CExPutVariationItem;
import app.l2nx.protocol.game.p557.wire.CExPutVariationStone;
import app.l2nx.protocol.game.p557.wire.CExRefundReq;
import app.l2nx.protocol.game.p557.wire.CExReorganizePledgeMember;
import app.l2nx.protocol.game.p557.wire.CExRequestBaseAttributeCancel;
import app.l2nx.protocol.game.p557.wire.CExRequestPostItemList;
import app.l2nx.protocol.game.p557.wire.CExRequestReceivedPostList;
import app.l2nx.protocol.game.p557.wire.CExRequestSentPost;
import app.l2nx.protocol.game.p557.wire.CExRqItemLink;
import app.l2nx.protocol.game.p557.wire.CExSaveInventoryOrder;
import app.l2nx.protocol.game.p557.wire.CExSaveUiSetting;
import app.l2nx.protocol.game.p557.wire.CExSetAcademyMaster;
import app.l2nx.protocol.game.p557.wire.CExSetPledgePowerGrade;
import app.l2nx.protocol.game.p557.wire.CExShowFortressMapInfo;
import app.l2nx.protocol.game.p557.wire.CExTargetActionMenu;
import app.l2nx.protocol.game.p557.wire.CExViewPledgeMemberInfo;
import app.l2nx.protocol.game.p557.wire.CExViewPledgePower;
import app.l2nx.protocol.game.p557.wire.CExViewPledgeWarlist;
import app.l2nx.protocol.game.p557.wire.CFriendAddReply;
import app.l2nx.protocol.game.p557.wire.CFriendAddRequest;
import app.l2nx.protocol.game.p557.wire.CFriendRemove;
import app.l2nx.protocol.game.p557.wire.CGetItemFromPet;
import app.l2nx.protocol.game.p557.wire.CGiveItemToPet;
import app.l2nx.protocol.game.p557.wire.CGiveNickname;
import app.l2nx.protocol.game.p557.wire.CItemList;
import app.l2nx.protocol.game.p557.wire.CJoinAlliance;
import app.l2nx.protocol.game.p557.wire.CJoinParty;
import app.l2nx.protocol.game.p557.wire.CJoinPledge;
import app.l2nx.protocol.game.p557.wire.CL2FriendSay;
import app.l2nx.protocol.game.p557.wire.CLinkHtml;
import app.l2nx.protocol.game.p557.wire.CMagicSkillUse;
import app.l2nx.protocol.game.p557.wire.CMakeMacro;
import app.l2nx.protocol.game.p557.wire.CManagePledgePower;
import app.l2nx.protocol.game.p557.wire.CMoveToLocation;
import app.l2nx.protocol.game.p557.wire.CNewCharacter;
import app.l2nx.protocol.game.p557.wire.COustAllianceMemberPledge;
import app.l2nx.protocol.game.p557.wire.COustPartyMember;
import app.l2nx.protocol.game.p557.wire.COustPledgeMember;
import app.l2nx.protocol.game.p557.wire.CPackageSend;
import app.l2nx.protocol.game.p557.wire.CPetGetItem;
import app.l2nx.protocol.game.p557.wire.CPetUseItem;
import app.l2nx.protocol.game.p557.wire.CPledgeCrest;
import app.l2nx.protocol.game.p557.wire.CPledgeInfo;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreBuyBuyListSend;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreBuyListSend;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreBuyListSet;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreListSet;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreSetMsg;
import app.l2nx.protocol.game.p557.wire.CReqAcquireSkill;
import app.l2nx.protocol.game.p557.wire.CRestart;
import app.l2nx.protocol.game.p557.wire.CRestoreCharacter;
import app.l2nx.protocol.game.p557.wire.CSay2;
import app.l2nx.protocol.game.p557.wire.CSellList;
import app.l2nx.protocol.game.p557.wire.CShortcutReg;
import app.l2nx.protocol.game.p557.wire.CSnoopQuit;
import app.l2nx.protocol.game.p557.wire.CStartPledgeWar;
import app.l2nx.protocol.game.p557.wire.CStopPledgeWar;
import app.l2nx.protocol.game.p557.wire.CTradeAdd;
import app.l2nx.protocol.game.p557.wire.CTradeDone;
import app.l2nx.protocol.game.p557.wire.CTradeRequest;
import app.l2nx.protocol.game.p557.wire.CTradeStart;
import app.l2nx.protocol.game.p557.wire.CTutorialLinkHtml;
import app.l2nx.protocol.game.p557.wire.CTutorialPassCmdToServer;
import app.l2nx.protocol.game.p557.wire.CUnequipItem;
import app.l2nx.protocol.game.p557.wire.CWarehouseDepositList;
import app.l2nx.protocol.game.p557.wire.CWarehouseWithdrawList;

/**
 * Every opcode the client can send has a route, the ones without a command an ignored one: the client sends more kinds
 * of packets just entering the world than the unknown opcodes a connection survives.
 */
final class P557Inbound {
    static final int EX_PREFIX = 0xD0;
    /** The highest extended opcode seen from the client, sent by its interface scripts. */
    static final int LAST_EX_OPCODE = 0x348;

    private static final int ICON_ACTION = 0x56;
    private static final int NAME_PET = 0x93;
    private static final int CHANGE_BLOCK_CHECKER_ENTRY = 0x57;
    private static final int VOTE_FOR_BLOCK_CHECKER = 0x59;
    private static final int BID_IN_ITEM_AUCTION = 0x36;
    private static final int SHOW_ITEM_AUCTION = 0x37;
    private static final int SHOW_GAME_POINTS = 0x89;
    private static final int SHOW_MALL_PRODUCTS = 0x8A;
    private static final int SHOW_MALL_PRODUCT = 0x8B;
    private static final int BUY_MALL_PRODUCT = 0x8C;
    private static final int SHOW_RECENT_MALL_PRODUCTS = 0x8D;
    private static final int ADD_MAIL_CONTACT = 0x84;
    private static final int REMOVE_MAIL_CONTACT = 0x85;
    private static final int SHOW_MAIL_CONTACTS = 0x86;
    private static final int SHOW_MAIL_FRIENDS = 0x87;
    private static final int SHOW_EVENT_RANKING = 0x7B;
    private static final int BOOKMARK = 0x4E;
    private static final int CLOSE_SHOP = 0x76;
    private static final int INSPECT_PLAYER = 0x7E;
    private static final int RESEND_SURROUNDINGS = 0x6E;
    private static final int RECOLOR_TITLE = 0x4C;
    private static final int RESET_TITLE = 0x4D;
    private static final int TAKE_PREMIUM_ITEM = 0x4F;
    private static final int SHOW_SEVEN_SIGNS = 0xC8;
    private static final int SHOW_RAID_POINTS = 0x3D;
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
    private static final int ASK_SECONDARY_PASSWORD = 0x0A9;
    private static final int ENTER_SECONDARY_PASSWORD = 0x0AA;
    private static final int SET_SECONDARY_PASSWORD = 0x0AB;
    private static final int SHOW_SIEGE_ATTACKERS = 0xAB;
    private static final int SHOW_SIEGE_DEFENDERS = 0xAC;
    private static final int CHANGE_SIEGE_ENTRY = 0xAD;
    private static final int DECIDE_SIEGE_DEFENDER = 0xAE;
    private static final int CHOOSE_SIEGE_TIME = 0xAF;
    private static final int SHOW_FORTRESS_SIEGES = 0x03C;
    private static final int CHANGE_TERRITORY_WAR_ENTRY = 0x54;
    private static final int SHOW_TERRITORIES = 0x55;
    private static final int CHALLENGE_TO_DUEL = 0x01B;
    private static final int ANSWER_DUEL_CHALLENGE = 0x01C;
    private static final int SURRENDER_DUEL = 0x042;
    private static final int END_MOVIE = 0x058;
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
    private static final int ANSWER_COUPLE_ACTION = 0x07A;
    private static final int BOARD_BOAT = 0x53;
    private static final int LEAVE_BOAT = 0x54;
    private static final int WALK_ON_BOAT = 0x75;
    private static final int STOP_ON_BOAT = 0x76;
    private static final int WALK_ON_AIRSHIP = 0x020;
    private static final int STEER_AIRSHIP = 0x035;
    private static final int LEAVE_PARTY = 0x44;
    private static final int SET_CLAN_CREST = 0x09;
    private static final int SET_ALLIANCE_CREST = 0x91;
    private static final int SHOW_ALLIANCE = 0x2E;
    private static final int LEAVE_ALLIANCE = 0x8E;
    private static final int DISSOLVE_ALLIANCE = 0x90;
    private static final int LEAVE_CLAN = 0x28;
    private static final int SHOW_RANKS = 0x13;
    private static final int SHOW_CLAN = 0x4D;
    private static final int SHOW_FRIENDS = 0x6A;
    private static final int LIST_FRIENDS = 0x79;
    private static final int QUEST_LIST = 0x62;
    private static final int MULTI_SELL_CHOOSE = 0xB0;
    private static final int OPEN_MAP = 0x6C;
    private static final int CURSED_WEAPON_LIST = 0x2A;
    private static final int CURSED_WEAPON_LOCATION = 0x2B;
    private static final int CASTLES = 0x39;
    private static final int FORTRESSES = 0x3A;
    private static final int CLAN_HALLS = 0x3B;
    private static final int SEEDS = 0x60;
    private static final int SENDABLE_FREIGHT = 0xA7;
    private static final int DRAW_HENNA = 0x6F;
    private static final int DRAWN_HENNAS = 0x70;
    private static final int PREVIEW_HENNA_ERASURE = 0x71;
    private static final int ERASE_HENNA = 0x72;
    private static final int HENNA_OFFERS = 0xC3;
    private static final int PREVIEW_HENNA = 0xC4;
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
    private static final int SKILL_LIST = 0x50;
    private static final int REENTRY_LOCKS = 0xBD;
    private static final int PARTY_ROOMS = 0x7F;
    private static final int ANNOUNCE_PARTY_ROOM = 0x2D4;
    private static final int LIST_CHANNEL_ROOMS = 0x5A;
    private static final int MANAGE_CHANNEL_ROOM = 0x5B;
    private static final int ENTER_CHANNEL_ROOM = 0x5C;
    private static final int OUST_FROM_CHANNEL_ROOM = 0x5D;
    private static final int DISMISS_CHANNEL_ROOM = 0x5E;
    private static final int LEAVE_CHANNEL_ROOM = 0x5F;
    private static final int LIST_CHANNEL_LEADERS = 0x61;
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
    private static final int START_ROTATING = 0x5B;
    private static final int FINISH_ROTATING = 0x5C;
    private static final int CANCEL_ENCHANT = 0x4B;
    private static final int REMOVE_ENCHANT_SUPPORT = 0x0E7;
    private static final int CLOSE_SELL_STORE = 0x96;
    private static final int CLOSE_BUY_STORE = 0x9C;
    // Packets of the rate limit on top of the one every frame pays, as for the High Five client.
    private static final int COSTLY = 9;
    private static final int SHOWN = 1;

    private static final InboundDecoder PING_ANSWER = (frame, connection) -> OpcodeTable.CONSUMED;

    private P557Inbound() {}

    static OpcodeTable build() {
        final OpcodeTable.Builder table = OpcodeTable.builder(EX_PREFIX);
        table.preAuthCommand(GameClientOpcode.LOGIN.opcode(), Authenticate.class, LoginDecoders::login);
        // The client's answer to the ping only proves the connection alive; any read already resets the idle timer.
        table.route(GameClientOpcode.NET_PING.opcode(), RouteKind.CONNECTION, PING_ANSWER);
        table.command(
                GameClientOpcode.CHARACTER_SELECT.opcode(), SelectCharacter.class, CharacterDecoders::characterSelect);
        table.command(CCharacterCreate.OPCODE, CreateCharacter.class, CharacterDecoders::characterCreate);
        table.command(CCharacterDelete.OPCODE, DeleteCharacter.class, CharacterDecoders::characterDelete);
        table.command(CNewCharacter.OPCODE, ListStartingClasses.class, AccountDecoders::startingClasses);
        table.command(CRestart.OPCODE, Restart.class, CharacterDecoders::restart);
        table.command(CRestoreCharacter.OPCODE, RestoreCharacter.class, CharacterDecoders::restoreCharacter);
        table.exCommand(CExCharacterBack.EX_OPCODE, ListCharacters.class, CharacterDecoders::characterBack);
        table.exCommand(CExCheckCharName.EX_OPCODE, CheckCharacterName.class, CharacterDecoders::checkCharName);
        table.command(GameClientOpcode.ENTER_WORLD.opcode(), EnterWorld.class, WorldDecoders::enterWorld);
        table.exCommand(GameClientExOpcode.EX_REQ_MANOR_LIST.opcode(), ListManorCastles.class, ManorDecoders::castles);
        table.exCommand(
                GameClientExOpcode.EX_LOAD_UI_SETTING.opcode(), LoadKeyMapping.class, WorldDecoders::loadUiSetting);
        table.exCommand(CExSaveUiSetting.EX_OPCODE, SaveKeyMapping.class, WorldDecoders::saveUiSetting);
        table.command(CSay2.OPCODE, SendChat.class, ChatDecoders::say2);
        table.command(CSnoopQuit.OPCODE, StopSnooping.class, ChatDecoders::snoopQuit);
        table.command(BYPASS_USER_CMD, RunUserCommand.class, ChatDecoders::userCommand);
        table.command(CMoveToLocation.OPCODE, MoveTo.class, MovementDecoders::moveToLocation);
        table.command(
                GameClientOpcode.VALIDATE_POSITION.opcode(), ReportPosition.class, MovementDecoders::validatePosition);
        table.command(CCanNotMoveAnymore.OPCODE, MoveBlocked.class, MovementDecoders::canNotMoveAnymore);
        table.command(GameClientOpcode.APPEARING.opcode(), CompleteTeleport.class, MovementDecoders::appearing);
        table.command(START_ROTATING, StartTurn.class, MovementDecoders::startTurn);
        table.command(FINISH_ROTATING, EndTurn.class, MovementDecoders::endTurn);
        table.command(BOARD_BOAT, BoardBoat.class, VehicleDecoders::board);
        table.command(LEAVE_BOAT, LeaveBoat.class, VehicleDecoders::leave);
        table.command(WALK_ON_BOAT, WalkOnBoat.class, VehicleDecoders::walkOnBoat);
        table.command(STOP_ON_BOAT, StopOnBoat.class, VehicleDecoders::stopOnBoat);
        table.exCommand(WALK_ON_AIRSHIP, WalkOnAirship.class, VehicleDecoders::walkOnAirship);
        table.exCommand(STEER_AIRSHIP, SteerAirship.class, VehicleDecoders::steer);
        table.command(GameClientOpcode.LOGOUT.opcode(), Logout.class, CharacterDecoders::logout);
        table.command(GameClientOpcode.ACTION.opcode(), ClickObject.class, ActionDecoders::action);
        table.exCommand(RECOMMEND, Recommend.class, ActionDecoders::recommend);
        table.exCommand(CExTargetActionMenu.EX_OPCODE, SelectTarget.class, ActionDecoders::select);
        // An order to a summon and a button of an airship have commands of their own.
        table.command(ICON_ACTION, Command.class, ActionDecoders::use);
        table.exCommand(ANSWER_COUPLE_ACTION, AnswerCoupleGesture.class, ActionDecoders::answerCouple);
        table.command(GameClientOpcode.TARGET_UNSELECTED.opcode(), ClearTarget.class, ActionDecoders::targetUnselected);
        table.command(
                GameClientOpcode.RESTART_POINT.opcode(), ReturnToRestartPoint.class, CombatDecoders::restartPoint);
        table.command(CAttack.OPCODE, AttackTarget.class, CombatDecoders::attack);
        table.command(CDlgAnswer.OPCODE, AnswerQuestion.class, QuestionDecoders::answer);
        table.command(QUEST_LIST, ShowQuestLog.class, QuestDecoders::questList);
        table.command(
                GameClientOpcode.REQUEST_SKILL_COOL_TIME.opcode(),
                ShowCooldowns.class,
                (frame, connection) -> ShowCooldowns.INSTANCE);
        table.command(CDestroyQuest.OPCODE, AbandonQuest.class, QuestDecoders::destroy);
        table.command(CShortcutReg.OPCODE, PlaceShortcut.class, ShortcutDecoders::register);
        table.command(CDelShortcut.OPCODE, RemoveShortcut.class, ShortcutDecoders::remove);
        table.command(CMakeMacro.OPCODE, SaveMacro.class, ShortcutDecoders::makeMacro);
        table.command(CDeleteMacro.OPCODE, DeleteMacro.class, ShortcutDecoders::deleteMacro);
        table.command(CLinkHtml.OPCODE, FollowLink.class, HtmlDecoders::linkHtml);
        table.command(GameClientOpcode.PASS_CMD_TO_SERVER.opcode(), FollowLink.class, HtmlDecoders::passCmdToServer);
        table.command(CTutorialLinkHtml.OPCODE, FollowTutorialLink.class, HtmlDecoders::tutorialLink);
        table.command(CTutorialPassCmdToServer.OPCODE, FollowTutorialLink.class, HtmlDecoders::tutorialPassCmdToServer);
        mail(table);
        map(table);
        party(table);
        matching(table);
        channelRooms(table);
        commandChannel(table);
        friends(table);
        clan(table);
        skills(table);
        deals(table);
        inventory(table);
        pet(table);
        store(table);
        recipes(table);
        table.extraCost(CSay2.OPCODE, COSTLY);
        table.extraCost(GameClientOpcode.PASS_CMD_TO_SERVER.opcode(), COSTLY);
        table.extraCost(CMoveToLocation.OPCODE, SHOWN);
        table.extraCost(GameClientOpcode.VALIDATE_POSITION.opcode(), SHOWN);
        table.extraCost(ICON_ACTION, SHOWN);
        table.extraCost(BOARD_BOAT, SHOWN);
        table.extraCost(LEAVE_BOAT, SHOWN);
        table.extraCost(WALK_ON_BOAT, SHOWN);
        table.exExtraCost(CExTargetActionMenu.EX_OPCODE, SHOWN);
        // Every item of the bag, each time it changes.
        table.exExtraCost(CExSaveInventoryOrder.EX_OPCODE, COSTLY);
        for (int exchange : new int[] {CTradeRequest.OPCODE, CTradeAdd.OPCODE, CTradeDone.OPCODE, CTradeStart.OPCODE}) {
            table.extraCost(exchange, COSTLY);
        }
        table.extraCosts(CommandCosts.EXTRA);
        for (int opcode = 0; opcode < EX_PREFIX; opcode++) {
            if (!table.has(opcode)) {
                table.route(opcode, RouteKind.IGNORE, unsupported(name(opcode)));
            }
        }
        for (int opcode = 0; opcode <= LAST_EX_OPCODE; opcode++) {
            if (!table.hasEx(opcode)) {
                table.exRoute(opcode, RouteKind.IGNORE, unsupported(exName(opcode)));
            }
        }
        return table.build();
    }

    private static void mail(OpcodeTable.Builder table) {
        table.exCommand(CExRequestPostItemList.EX_OPCODE, ListMailableItems.class, MailDecoders::requestPostItemList);
        table.exCommand(GameClientExOpcode.EX_SEND_POST.opcode(), SendMail.class, MailDecoders::sendPost);
        table.exCommand(
                CExRequestReceivedPostList.EX_OPCODE, ListReceivedMail.class, MailDecoders::requestReceivedPostList);
        table.exCommand(
                GameClientExOpcode.EX_DELETE_RECEIVED_POST.opcode(),
                DeleteReceivedMail.class,
                MailDecoders::deleteReceivedPost);
        table.exCommand(
                GameClientExOpcode.EX_REQUEST_RECEIVED_POST.opcode(),
                OpenReceivedMail.class,
                MailDecoders::requestReceivedPost);
        table.exCommand(
                GameClientExOpcode.EX_RECEIVE_POST.opcode(), ReceiveAttachments.class, MailDecoders::receivePost);
        table.exCommand(GameClientExOpcode.EX_REJECT_POST.opcode(), ReturnMail.class, MailDecoders::rejectPost);
        table.exCommand(
                GameClientExOpcode.EX_REQUEST_SENT_POST_LIST.opcode(),
                ListSentMail.class,
                MailDecoders::requestSentPostList);
        table.exCommand(
                GameClientExOpcode.EX_DELETE_SENT_POST.opcode(), DeleteSentMail.class, MailDecoders::deleteSentPost);
        table.exCommand(CExRequestSentPost.EX_OPCODE, OpenSentMail.class, MailDecoders::requestSentPost);
        table.exCommand(
                GameClientExOpcode.EX_CANCEL_SEND_POST.opcode(), CancelMail.class, MailDecoders::cancelSendPost);
    }

    private static void clan(OpcodeTable.Builder table) {
        table.command(CPledgeInfo.OPCODE, AskClanName.class, ClanDecoders::name);
        table.command(CPledgeCrest.OPCODE, AskCrest.class, ClanDecoders::crest);
        table.command(CAllianceCrest.OPCODE, AskCrest.class, ClanDecoders::allianceCrest);
        table.command(SET_CLAN_CREST, UploadCrest.class, ClanDecoders::setCrest);
        table.command(SET_ALLIANCE_CREST, UploadCrest.class, ClanDecoders::setAllianceCrest);
        table.command(CManagePledgePower.OPCODE, ManageRank.class, ClanDecoders::rank);
        table.exCommand(CExSetAcademyMaster.EX_OPCODE, ChangeSponsor.class, ClanDecoders::sponsor);
        table.exCommand(SHOW_RANKS, ShowRanks.class, ClanDecoders::ranks);
        table.exCommand(CExViewPledgePower.EX_OPCODE, ShowMemberRank.class, ClanDecoders::memberRank);
        table.exCommand(CExSetPledgePowerGrade.EX_OPCODE, SetMemberRank.class, ClanDecoders::setMemberRank);
        table.exCommand(CExViewPledgeMemberInfo.EX_OPCODE, ShowMember.class, ClanDecoders::member);
        table.exCommand(CExReorganizePledgeMember.EX_OPCODE, ExchangeMembers.class, ClanDecoders::exchange);
        table.command(CStartPledgeWar.OPCODE, DeclareWar.class, ClanDecoders::declareWar);
        table.command(CStopPledgeWar.OPCODE, EndWar.class, ClanDecoders::stopWar);
        table.exCommand(CExViewPledgeWarlist.EX_OPCODE, ShowWars.class, ClanDecoders::wars);
        table.command(SHOW_ALLIANCE, ShowAlliance.class, ClanDecoders::showAlliance);
        table.command(CJoinAlliance.OPCODE, InviteToAlliance.class, ClanDecoders::inviteToAlliance);
        table.command(CAnswerJoinAlliance.OPCODE, AnswerAllianceInvitation.class, ClanDecoders::answerAlliance);
        table.command(LEAVE_ALLIANCE, LeaveAlliance.class, ClanDecoders::leaveAlliance);
        table.command(COustAllianceMemberPledge.OPCODE, ExpelFromAlliance.class, ClanDecoders::expelFromAlliance);
        table.command(DISSOLVE_ALLIANCE, DissolveAlliance.class, ClanDecoders::dissolveAlliance);
        table.command(CGiveNickname.OPCODE, ChangeTitle.class, ClanDecoders::title);
        table.command(CJoinPledge.OPCODE, InviteToClan.class, ClanDecoders::invite);
        table.command(CAnswerJoinPledge.OPCODE, AnswerClanInvitation.class, ClanDecoders::answer);
        table.command(LEAVE_CLAN, LeaveClan.class, ClanDecoders::leave);
        table.command(COustPledgeMember.OPCODE, ExpelFromClan.class, ClanDecoders::expel);
        table.command(SHOW_CLAN, ShowClan.class, ClanDecoders::show);
    }

    private static void friends(OpcodeTable.Builder table) {
        table.command(CBlockPacket.OPCODE, UseBlockList.class, BlockDecoders::block);
        table.command(CBuilderCommand.OPCODE, UseAdminCommand.class, ChatDecoders::adminCommand);
        table.command(CFriendAddRequest.OPCODE, InviteFriend.class, FriendDecoders::invite);
        table.command(CFriendAddReply.OPCODE, AnswerFriendInvitation.class, FriendDecoders::answer);
        table.command(CFriendRemove.OPCODE, EndFriendship.class, FriendDecoders::end);
        table.command(LIST_FRIENDS, ListFriends.class, FriendDecoders::list);
        table.command(SHOW_FRIENDS, ShowFriends.class, FriendDecoders::show);
        table.command(CL2FriendSay.OPCODE, SayToFriend.class, FriendDecoders::say);
    }

    /** What the map of the client asks for. */
    private static void map(OpcodeTable.Builder table) {
        table.command(OPEN_MAP, OpenMap.class, SevenSignsDecoders::openMap);
        table.exCommand(CURSED_WEAPON_LIST, ListCursedWeapons.class, CursedWeaponDecoders::list);
        table.exCommand(CURSED_WEAPON_LOCATION, LocateCursedWeapons.class, CursedWeaponDecoders::locate);
        table.exCommand(CASTLES, ShowCastles.class, ResidenceDecoders::castles);
        table.exCommand(FORTRESSES, ShowFortresses.class, ResidenceDecoders::fortresses);
        table.exCommand(CLAN_HALLS, ShowClanHalls.class, ResidenceDecoders::clanHalls);
        table.exCommand(CExShowFortressMapInfo.EX_OPCODE, ShowFortressMap.class, ResidenceDecoders::fortressMap);
        table.exCommand(SEEDS, ShowSeeds.class, ResidenceDecoders::seeds);
        table.exCommand(REENTRY_LOCKS, ShowReentryLocks.class, ReflectionDecoders::reentryLocks);
    }

    private static void party(OpcodeTable.Builder table) {
        table.command(CJoinParty.OPCODE, InviteToParty.class, PartyDecoders::invite);
        table.command(CAnswerJoinParty.OPCODE, AnswerPartyInvitation.class, PartyDecoders::answer);
        table.command(LEAVE_PARTY, LeaveParty.class, PartyDecoders::leave);
        table.command(COustPartyMember.OPCODE, DismissPartyMember.class, PartyDecoders::dismiss);
        table.exCommand(CExHandOverPartyMaster.EX_OPCODE, ChangePartyLeader.class, PartyDecoders::changeLeader);
        table.exCommand(
                CExPartyLootingModify.EX_OPCODE, ProposePartyDistribution.class, PartyDecoders::proposeDistribution);
        table.exCommand(
                CExPartyLootingModifyAgreement.EX_OPCODE,
                AnswerPartyDistribution.class,
                PartyDecoders::answerDistribution);
    }

    private static void skills(OpcodeTable.Builder table) {
        table.command(SKILL_LIST, ShowSkills.class, (frame, connection) -> ShowSkills.INSTANCE);
        table.command(CMagicSkillUse.OPCODE, UseSkill.class, SkillDecoders::use);
        table.exCommand(CExMagicSkillUseGround.EX_OPCODE, UseSkill.class, SkillDecoders::useOnTheGround);
        table.exCommand(CExDispel.EX_OPCODE, DispelAbnormal.class, SkillDecoders::dispel);
        table.command(CAcquireSkillInfo.OPCODE, AskSkillToLearn.class, SkillDecoders::askToLearn);
        table.command(CReqAcquireSkill.OPCODE, LearnSkill.class, SkillDecoders::learn);
    }

    private static void deals(OpcodeTable.Builder table) {
        table.command(MULTI_SELL_CHOOSE, ExchangeByList.class, ShopDecoders::exchange);
        table.command(CBuyList.OPCODE, BuyFromShop.class, ShopDecoders::buy);
        table.command(TRY_ON_ITEMS, TryOnItems.class, TryOnDecoders::tryOn);
        table.command(CSellList.OPCODE, SellToShop.class, ShopDecoders::sell);
        table.exCommand(CExRefundReq.EX_OPCODE, TakeRefund.class, ShopDecoders::refund);
        table.command(CTradeRequest.OPCODE, AskForExchange.class, ExchangeDecoders::request);
        table.command(CTradeStart.OPCODE, AnswerExchange.class, ExchangeDecoders::answer);
        table.command(CTradeAdd.OPCODE, OfferItem.class, ExchangeDecoders::addItem);
        table.command(CTradeDone.OPCODE, ConfirmExchange.class, ExchangeDecoders::done);
        table.command(SENDABLE_FREIGHT, ShowSendableFreight.class, FreightDecoders::sendable);
        table.command(CPackageSend.OPCODE, SendFreight.class, FreightDecoders::send);
        table.command(CWarehouseDepositList.OPCODE, DepositItems.class, WarehouseDecoders::deposit);
        table.command(CWarehouseWithdrawList.OPCODE, WithdrawItems.class, WarehouseDecoders::withdraw);
    }

    private static void inventory(OpcodeTable.Builder table) {
        table.command(CItemList.OPCODE, ShowInventory.class, InventoryDecoders::list);
        table.command(CUnequipItem.OPCODE, TakeOffItem.class, InventoryDecoders::unequip);
        table.command(CDropItem.OPCODE, DropItem.class, InventoryDecoders::drop);
        table.command(GameClientOpcode.USE_ITEM.opcode(), UseItem.class, InventoryDecoders::use);
        table.command(GameClientOpcode.REQUEST_ENCHANT_ITEM.opcode(), EnchantItem.class, EnchantDecoders::enchant);
        table.exCommand(
                GameClientExOpcode.EX_TRY_TO_PUT_ENCHANT_TARGET_ITEM.opcode(),
                PutEnchantItem.class,
                EnchantDecoders::putItem);
        table.exCommand(
                GameClientExOpcode.EX_TRY_TO_PUT_ENCHANT_SUPPORT_ITEM.opcode(),
                PutEnchantSupport.class,
                EnchantDecoders::putSupport);
        table.exCommand(CExAddEnchantScrollItem.EX_OPCODE, PutEnchantScroll.class, EnchantDecoders::putScroll);
        table.exCommand(REMOVE_ENCHANT_SUPPORT, TakeEnchantSupportOut.class, EnchantDecoders::takeSupportOut);
        table.exCommand(CExEnchantSkillInfo.EX_OPCODE, ShowSkillEnchants.class, EnchantDecoders::skillEnchants);
        table.exCommand(
                CExEnchantSkill.PRICE_EX_OPCODE, ShowSkillEnchantPrice.class, EnchantDecoders::skillEnchantPrice);
        table.exCommand(CExEnchantSkill.EX_OPCODE, EnchantSkill.class, EnchantDecoders::enchantSkill);
        table.exCommand(CExPutVariationItem.TO_AUGMENT, PlaceItemToAugment.class, AugmentationDecoders::placeItem);
        table.exCommand(CExPutVariationStone.EX_OPCODE, PlaceLifeStone.class, AugmentationDecoders::placeStone);
        table.exCommand(CExPutVariationFee.EX_OPCODE, PlaceGemstones.class, AugmentationDecoders::placeGemstones);
        table.exCommand(
                GameClientExOpcode.EX_REQUEST_REFINE.opcode(), RollAugmentation.class, AugmentationDecoders::roll);
        table.exCommand(
                GameClientExOpcode.EX_APPLY_VARIATION_OPTION.opcode(),
                ApplyAugmentation.class,
                AugmentationDecoders::apply);
        table.exCommand(
                CExPutVariationItem.FOR_REMOVAL, PlaceItemForRemoval.class, AugmentationDecoders::placeForRemoval);
        table.exCommand(CExPutVariationItem.REMOVE, RemoveAugmentation.class, AugmentationDecoders::remove);
        table.exCommand(CANCEL_ENCHANT, CancelEnchant.class, EnchantDecoders::cancel);
        table.exCommand(
                GameClientExOpcode.EX_CHOOSE_INVENTORY_ATTRIBUTE_ITEM.opcode(),
                EnchantAttribute.class,
                EnchantDecoders::attribute);
        table.exCommand(
                CExRequestBaseAttributeCancel.EX_OPCODE, RemoveAttribute.class, EnchantDecoders::removeAttribute);
        table.command(HENNA_OFFERS, ShowHennaOffers.class, HennaDecoders::offers);
        table.command(PREVIEW_HENNA, PreviewHenna.class, HennaDecoders::preview);
        table.command(DRAW_HENNA, DrawHenna.class, HennaDecoders::draw);
        table.command(DRAWN_HENNAS, ShowDrawnHennas.class, HennaDecoders::drawn);
        table.command(PREVIEW_HENNA_ERASURE, PreviewHennaErasure.class, HennaDecoders::previewErasure);
        table.command(ERASE_HENNA, EraseHenna.class, HennaDecoders::erase);
        table.command(CDestroyItem.OPCODE, DestroyItem.class, InventoryDecoders::destroy);
        table.exCommand(CExAutoSoulshot.EX_OPCODE, SwitchAutoShots.class, InventoryDecoders::autoSoulshot);
        table.exCommand(CExSaveInventoryOrder.EX_OPCODE, ArrangeInventory.class, InventoryDecoders::arrange);
        table.exCommand(CExRqItemLink.EX_OPCODE, ShowLinkedItem.class, InventoryDecoders::linkedItem);
    }

    private static void pet(OpcodeTable.Builder table) {
        table.command(CGiveItemToPet.OPCODE, GiveToPet.class, PetDecoders::give);
        table.command(CGetItemFromPet.OPCODE, TakeFromPet.class, PetDecoders::take);
        table.command(CPetUseItem.OPCODE, UsePetItem.class, PetDecoders::use);
        table.command(CPetGetItem.OPCODE, SendPetToPickUp.class, PetDecoders::pickUp);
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
        table.exCommand(SHOW_EVENT_RANKING, ShowEventRanking.class, MinigameDecoders::ranking);
        table.exCommand(BOOKMARK, Command.class, BookmarkDecoders::bookmark);
        // What was sold or bought is not in the inventory the client shows until it asks.
        table.exCommand(CLOSE_SHOP, ShowInventory.class, InventoryDecoders::list);
        table.command(INSPECT_PLAYER, InspectPlayer.class, AdminDecoders::inspect);
        table.command(RESEND_SURROUNDINGS, ResendSurroundings.class, AccountDecoders::surroundings);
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
    }

    // How the owner asks for the windows that fill the lists comes with the actions of a character.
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

    private static void store(OpcodeTable.Builder table) {
        table.command(CPrivateStoreBuyListSend.OPCODE, BuyFromStore.class, StoreDecoders::buy);
        table.command(CPrivateStoreBuyBuyListSend.OPCODE, SellToStore.class, StoreDecoders::sell);
        table.command(CPrivateStoreListSet.OPCODE, OpenSellStore.class, StoreDecoders::openSelling);
        table.command(CPrivateStoreBuyListSet.OPCODE, OpenBuyStore.class, StoreDecoders::openBuying);
        table.command(CLOSE_SELL_STORE, CloseStore.class, StoreDecoders::close);
        table.command(CLOSE_BUY_STORE, CloseStore.class, StoreDecoders::close);
        table.command(CPrivateStoreSetMsg.SELL_OPCODE, WriteSign.class, StoreDecoders::signOfSelling);
        table.command(CPrivateStoreSetMsg.BUY_OPCODE, WriteSign.class, StoreDecoders::signOfBuying);
        table.exCommand(CPrivateStoreSetMsg.PACKAGE_EX_OPCODE, WriteSign.class, StoreDecoders::signOfPackage);
        for (int opcode : new int[] {
            CPrivateStoreBuyListSend.OPCODE,
            CPrivateStoreBuyBuyListSend.OPCODE,
            CPrivateStoreListSet.OPCODE,
            CPrivateStoreBuyListSet.OPCODE,
            CLOSE_SELL_STORE,
            CLOSE_BUY_STORE,
            CPrivateStoreSetMsg.SELL_OPCODE,
            CPrivateStoreSetMsg.BUY_OPCODE
        }) {
            table.extraCost(opcode, COSTLY);
        }
        table.exExtraCost(CPrivateStoreSetMsg.PACKAGE_EX_OPCODE, COSTLY);
    }

    private static InboundDecoder unsupported(String name) {
        return (frame, connection) -> {
            connection.metrics().unsupportedInbound(P557Adapter.ID, name);
            return OpcodeTable.IGNORED;
        };
    }

    private static String name(int opcode) {
        final GameClientOpcode known = GameClientOpcode.of(opcode);
        return known == null ? "0x%02X".formatted(opcode) : known.name();
    }

    private static String exName(int opcode) {
        final GameClientExOpcode known = GameClientExOpcode.of(opcode);
        return known == null ? "0x%02X:0x%02X".formatted(EX_PREFIX, opcode) : known.name();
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
        table.exCommand(
                ANNOUNCE_PARTY_ROOM, AnnouncePartyRoom.class, (frame, connection) -> AnnouncePartyRoom.INSTANCE);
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
