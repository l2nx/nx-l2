/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.CharacterAction;
import app.l2nx.highfive.character.CoupleGestures;
import app.l2nx.highfive.character.Gestures;
import app.l2nx.highfive.character.ReportedBots;
import app.l2nx.highfive.combat.FakeDeaths;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.BotReportTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.recipe.WorkshopWindows;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.trade.StoreWindows;
import app.l2nx.highfive.util.PacketLimit;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
class UseActionHandler implements ContextCommandHandler<Player, UseAction> {
    private static final Set<CharacterAction> WHILE_TRANSFORMED =
            EnumSet.of(CharacterAction.WALK_OR_RUN, CharacterAction.REPORT_BOT);

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, UseAction command) {
        final CharacterAction action = CharacterAction.byNumber(command.number());
        if ((action == null) || !isAble(player, action)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (ReportedBots.mayNot(player, action.getNumber())) {
            player.tell(MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        switch (action) {
            case SIT_OR_STAND -> {
                if (FakeDeaths.isLying(player)) {
                    FakeDeaths.getUp(player);
                } else {
                    Seats.sitOrStand(player);
                }
            }
            case WALK_OR_RUN -> walkOrRun(player);
            case SELL, SELL_AS_A_WHOLE, BUY, DWARVEN_WORKSHOP, COMMON_WORKSHOP -> openOwnWindow(player, action);
            case REPORT_BOT -> reportBot(player);
            case EXCHANGE_BOWS, HIGH_FIVE, COUPLE_DANCE -> CoupleGestures.ask(player, action.getGesture());
            default -> Gestures.make(player, action.getGesture());
        }
    }

    /** Each sends the whole bag or a recipe book, and looks for another store too close. */
    private static void openOwnWindow(Player player, CharacterAction action) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.INVENTORY)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        switch (action) {
            case SELL -> StoreWindows.editSellList(player, false);
            case SELL_AS_A_WHOLE -> StoreWindows.editSellList(player, true);
            case BUY -> StoreWindows.editBuyList(player);
            case DWARVEN_WORKSHOP -> WorkshopWindows.edit(player, true);
            case COMMON_WORKSHOP -> WorkshopWindows.edit(player, false);
            default -> throw new IllegalArgumentException("No window of its own: " + action);
        }
    }

    private static boolean isAble(Player player, CharacterAction action) {
        return !player.isDead()
                && !player.isOutOfControl()
                && (!FakeDeaths.isLying(player) || (action == CharacterAction.SIT_OR_STAND))
                && (!Shapes.isTransformed(player) || WHILE_TRANSFORMED.contains(action));
    }

    private static void walkOrRun(Player player) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.GESTURE)) {
            player.tell(ActionCancelled.INSTANCE);
        } else if (player.isRunning()) {
            player.setWalking();
        } else {
            player.setRunning();
        }
    }

    private static void reportBot(Player player) {
        if (GameSettings.BOT_REPORTS.get().enabled()) {
            BotReportTable.getInstance().reportBot(player);
        } else {
            player.tell(ServerText.FEATURE_DISABLED);
        }
    }
}
