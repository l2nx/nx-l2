/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLevelChanged;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogin;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerPressTutorialMark;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionChange;
import app.l2nx.highfive.mechanics.events.holders.actor.player.inventory.OnPlayerItemAdd;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class PlayerHooks {
    private final ScriptRegistration on;

    /** In the pass after a character has entered the game. */
    public PlayerHooks entered(Consumer<Player> handler) {
        on.listenToPlayers(
                EventType.ON_PLAYER_LOGIN,
                "entry of a player",
                (OnPlayerLogin entry) -> handler.accept(entry.player()));
        return this;
    }

    /**
     * In the pass after a level change, up or down.
     *
     * @param handler takes the level this change has brought; the player may have got another one since
     */
    public PlayerHooks levelChanged(ObjIntConsumer<Player> handler) {
        on.listenToPlayers(
                EventType.ON_PLAYER_LEVEL_CHANGED,
                "change of a level",
                (OnPlayerLevelChanged change) -> handler.accept(change.player(), change.newLevel()));
        return this;
    }

    /** The new class is in already; also told when another class of the character comes into play. */
    public PlayerHooks classTransferred(Consumer<Player> handler) {
        on.listenToPlayers(
                EventType.ON_PLAYER_PROFESSION_CHANGE,
                "transfer of a class",
                (OnPlayerProfessionChange transfer) -> handler.accept(transfer.player()));
        return this;
    }

    /** @param number of the tutorial mark; the client names it, so the player may not have been shown it */
    public PlayerHooks markPressed(int number, Consumer<PageClick> handler) {
        on.listenToPlayers(
                EventType.ON_PLAYER_PRESS_TUTORIAL_MARK, "press of a mark", (OnPlayerPressTutorialMark press) -> {
                    if (press.markId() == number) {
                        handler.accept(on.pageClickOf(press.player()));
                    }
                });
        return this;
    }

    /**
     * In the pass after it, so the item may be gone again. Not told of an item that joins a stack already held by a
     * transfer or a committed transaction (as from a mail), nor of one {@code addItem} takes in without an actor.
     */
    public PlayerHooks itemReceived(BiConsumer<Player, Item> handler) {
        on.listenToPlayers(
                EventType.ON_PLAYER_ITEM_ADD,
                "receipt of an item",
                (OnPlayerItemAdd receipt) -> handler.accept(receipt.player(), receipt.item()));
        return this;
    }
}
