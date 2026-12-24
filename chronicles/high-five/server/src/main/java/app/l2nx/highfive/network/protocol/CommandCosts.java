/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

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
import app.l2nx.highfive.character.command.CreateCharacter;
import app.l2nx.highfive.character.command.DeleteCharacter;
import app.l2nx.highfive.character.command.ListCharacters;
import app.l2nx.highfive.chat.command.RunUserCommand;
import app.l2nx.highfive.clan.command.ExpelFromAlliance;
import app.l2nx.highfive.clan.command.ShowAlliance;
import app.l2nx.highfive.clan.command.ShowWars;
import app.l2nx.highfive.freight.command.ShowSendableFreight;
import app.l2nx.highfive.friend.command.EndFriendship;
import app.l2nx.highfive.henna.command.ShowHennaOffers;
import app.l2nx.highfive.login.command.EnterSecondaryPassword;
import app.l2nx.highfive.login.command.SetSecondaryPassword;
import app.l2nx.highfive.manor.command.PlanCrops;
import app.l2nx.highfive.manor.command.PlanSeeds;
import app.l2nx.highfive.olympiad.command.ShowOlympiadMatches;
import app.l2nx.highfive.petition.command.ListGameMasters;
import app.l2nx.highfive.quest.command.AbandonQuest;
import app.l2nx.highfive.quest.command.ShowQuestLog;
import app.l2nx.highfive.recipe.command.OpenRecipeBook;
import app.l2nx.highfive.recipe.command.ShowWorkshop;
import app.l2nx.highfive.sevensigns.command.ShowSevenSigns;
import app.l2nx.highfive.shop.command.ShowMallProducts;
import app.l2nx.highfive.shortcut.command.DeleteMacro;
import app.l2nx.highfive.shortcut.command.LoadKeyMapping;
import app.l2nx.highfive.shortcut.command.RemoveShortcut;
import app.l2nx.highfive.shortcut.command.SaveKeyMapping;
import app.l2nx.highfive.shortcut.command.SaveMacro;
import app.l2nx.highfive.siege.command.ShowSiegeAttackers;
import app.l2nx.highfive.siege.command.ShowSiegeDefenders;
import app.l2nx.highfive.trade.command.CloseStore;
import java.util.Map;

/**
 * What the rate limit charges for a command that costs the server more than it takes to send, on top of the one packet of
 * its frame. Over the rate it waits its turn, nothing is refused.
 */
public final class CommandCosts {
    /** Ten packets in all. */
    private static final int COSTLY = 9;

    private static final int DOUBLE = 1;

    /** Up to 12 KiB either way. */
    private static final int KEY_MAPPING = 24;

    public static final Map<Class<? extends Command>, Integer> EXTRA = Map.ofEntries(
            // They read or write the database.
            Map.entry(CancelMail.class, COSTLY),
            Map.entry(DeleteReceivedMail.class, COSTLY),
            Map.entry(DeleteSentMail.class, COSTLY),
            Map.entry(ListReceivedMail.class, COSTLY),
            Map.entry(ListSentMail.class, COSTLY),
            Map.entry(OpenReceivedMail.class, COSTLY),
            Map.entry(OpenSentMail.class, COSTLY),
            Map.entry(ReceiveAttachments.class, COSTLY),
            Map.entry(ReturnMail.class, COSTLY),
            Map.entry(SendMail.class, COSTLY),
            Map.entry(CreateCharacter.class, COSTLY),
            Map.entry(DeleteCharacter.class, COSTLY),
            Map.entry(ListCharacters.class, COSTLY),
            Map.entry(EndFriendship.class, COSTLY),
            Map.entry(EnterSecondaryPassword.class, COSTLY),
            Map.entry(SetSecondaryPassword.class, COSTLY),
            // They send a whole list again, or look through what the world holds.
            Map.entry(AbandonQuest.class, COSTLY),
            Map.entry(DeleteMacro.class, COSTLY),
            Map.entry(ExpelFromAlliance.class, COSTLY),
            Map.entry(ListGameMasters.class, COSTLY),
            Map.entry(LoadKeyMapping.class, KEY_MAPPING),
            Map.entry(SaveKeyMapping.class, KEY_MAPPING),
            Map.entry(ListMailableItems.class, COSTLY),
            Map.entry(OpenRecipeBook.class, COSTLY),
            Map.entry(RunUserCommand.class, COSTLY),
            Map.entry(SaveMacro.class, COSTLY),
            Map.entry(PlanCrops.class, COSTLY),
            Map.entry(PlanSeeds.class, COSTLY),
            Map.entry(ShowAlliance.class, COSTLY),
            Map.entry(ShowHennaOffers.class, COSTLY),
            Map.entry(ShowOlympiadMatches.class, COSTLY),
            Map.entry(ShowMallProducts.class, COSTLY),
            Map.entry(ShowQuestLog.class, COSTLY),
            Map.entry(ShowSendableFreight.class, COSTLY),
            Map.entry(ShowSevenSigns.class, COSTLY),
            Map.entry(ShowSiegeAttackers.class, COSTLY),
            Map.entry(ShowSiegeDefenders.class, COSTLY),
            Map.entry(ShowWars.class, COSTLY),
            Map.entry(ShowWorkshop.class, COSTLY),
            // As every other packet of a store: a workshop is closed by the same command.
            Map.entry(CloseStore.class, COSTLY),
            // The bars go out again, and a player clears a page quickly.
            Map.entry(RemoveShortcut.class, DOUBLE));

    private CommandCosts() {}
}
