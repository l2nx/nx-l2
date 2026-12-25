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
package app.l2nx.highfive.teleport;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.Breath;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.teleport.model.SavedBookmarks;
import app.l2nx.highfive.teleport.repository.BookmarkTable;
import app.l2nx.highfive.teleport.view.Bookmark;
import app.l2nx.highfive.teleport.view.BookmarksShown;
import it.unimi.dsi.fastutil.ints.Int2ObjectSortedMap;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/** A player saves the place where they stand and teleports back to it later (My Teleports). */
@Component
@RequiredArgsConstructor
public class Bookmarks implements PlayerLifecycle {
    /** One is used up by each teleport. */
    private static final int TELEPORT_SCROLL = 13016;
    /**
     * The usual price of saving a place. The price itself is a setting; only for this item does the client have a refusal of
     * its own.
     */
    private static final int TELEPORT_FLAG = 20033;

    /** Where the input fields of the client end, for the name and for the tag. */
    private static final int MAX_TEXT_LENGTH = 50;

    private static final List<ZoneId> NO_SAVE_ZONES =
            List.of(ZoneId.SIEGE, ZoneId.CLAN_HALL, ZoneId.JAIL, ZoneId.CASTLE, ZoneId.NO_SUMMON_FRIEND, ZoneId.FORT);

    private final BookmarkTable table;

    /**
     * The number of slots is a column of the character itself, so it is there before the saved places, which
     * {@link #loaded} adds.
     */
    public static void startWith(Player player, int slots) {
        SavedBookmarks.KEY.attach(player, new SavedBookmarks(slots));
    }

    public static int slotsOf(Player player) {
        return SavedBookmarks.KEY.require(player).getSlots();
    }

    public static void addSlots(Player player, int slots) {
        final SavedBookmarks saved = SavedBookmarks.KEY.require(player);
        saved.setSlots(saved.getSlots() + slots);
        show(player);
    }

    public static void show(Player player) {
        final SavedBookmarks saved = SavedBookmarks.KEY.require(player);
        player.getPort()
                .emit(new BookmarksShown(
                        saved.getSlots(), List.copyOf(saved.getById().values())));
    }

    /** Saves the place where the player stands. */
    public static void save(Player player, int icon, String tag, String name) {
        if (!isAllowed(tag, name)) {
            return;
        }
        final MessageKey refusal = refusalToSave(player);
        if (refusal != null) {
            tell(player, refusal);
            return;
        }
        final SavedBookmarks saved = SavedBookmarks.KEY.require(player);
        final Int2ObjectSortedMap<Bookmark> byId = saved.getById();
        if (byId.size() >= saved.getSlots()) {
            tell(player, MessageKey.BOOKMARKS_FULL);
            return;
        }
        if (!payForSaving(player)) {
            return;
        }
        int id = 1;
        while (byId.containsKey(id)) {
            id++;
        }
        byId.put(
                id,
                Bookmark.builder()
                        .id(id)
                        .x(player.getX())
                        .y(player.getY())
                        .z(player.getZ())
                        .icon(icon)
                        .tag(tag)
                        .name(name)
                        .build());
        show(player);
    }

    public static void change(Player player, int id, int icon, String tag, String name) {
        if (!isAllowed(tag, name)) {
            return;
        }
        SavedBookmarks.KEY
                .require(player)
                .getById()
                .computeIfPresent(
                        id,
                        (_, bookmark) -> bookmark.toBuilder()
                                .icon(icon)
                                .tag(tag)
                                .name(name)
                                .build());
        show(player);
    }

    public static void delete(Player player, int id) {
        if (SavedBookmarks.KEY.require(player).getById().remove(id) != null) {
            show(player);
        }
    }

    public static void teleport(Player player, int id) {
        // The request sent again before the first teleport ends must not cost a second scroll.
        if (player.isTeleporting()) {
            return;
        }
        final MessageKey refusal = refusalToTeleport(player);
        if (refusal != null) {
            tell(player, refusal);
            return;
        }
        final Item scroll = player.getInventory().getItemByItemId(TELEPORT_SCROLL);
        if (scroll == null) {
            tell(player, MessageKey.BOOKMARK_TELEPORT_ITEM_MISSING);
            return;
        }
        final Bookmark bookmark = SavedBookmarks.KEY.require(player).getById().get(id);
        if (bookmark != null) {
            Items.charge(ItemProcessType.NONE, player, scroll, 1, null);
            player.teleToLocation(new Location(bookmark.x(), bookmark.y(), bookmark.z()), false);
        }
        show(player);
    }

    /** Only a new character comes here without {@link #startWith}: it has no slots yet. */
    @Override
    public void loaded(Player player, SavedRows rows) {
        if (SavedBookmarks.KEY.get(player) == null) {
            startWith(player, 0);
        }
        final Int2ObjectSortedMap<Bookmark> byId =
                SavedBookmarks.KEY.require(player).getById();
        rows.of(table)
                .forEach(row -> byId.put(
                        row.id().bookmarkId(),
                        Bookmark.builder()
                                .id(row.id().bookmarkId())
                                .x(row.x())
                                .y(row.y())
                                .z(row.z())
                                .icon(row.icon())
                                .tag(row.tag())
                                .name(row.name())
                                .build()));
    }

    /** The client sends neither a blank name nor longer texts, so a refusal needs no message. */
    private static boolean isAllowed(String tag, String name) {
        return StringUtils.isNotBlank(name)
                && (name.length() <= MAX_TEXT_LENGTH)
                && (StringUtils.length(tag) <= MAX_TEXT_LENGTH);
    }

    private static boolean payForSaving(Player player) {
        final int itemId = GameSettings.TELEPORT.get().bookmarkItem();
        if (itemId <= 0) {
            return true;
        }
        final Item item = player.getInventory().getItemByItemId(itemId);
        if (item == null) {
            tell(player, itemId == TELEPORT_FLAG ? MessageKey.BOOKMARK_FLAG_MISSING : MessageKey.INCORRECT_ITEM_COUNT);
            return false;
        }
        Items.charge(ItemProcessType.NONE, player, item, 1, null);
        return true;
    }

    /** @return {@code null} when nothing forbids it */
    private static MessageKey refusalToTeleport(Player player) {
        final MessageKey refusal = refusalOfState(player);
        if (refusal != null) {
            return refusal;
        }
        if (Breath.isHeld(player)) {
            return MessageKey.BOOKMARK_UNDER_WATER;
        }
        return isInForbiddenPlace(player) ? MessageKey.BOOKMARK_NO_TELEPORT_FROM_HERE : null;
    }

    /** @return {@code null} when nothing forbids it */
    private static MessageKey refusalToSave(Player player) {
        final MessageKey refusal = refusalOfState(player);
        if (refusal != null) {
            return refusal;
        }
        if (player.isInInstance()) {
            return MessageKey.BOOKMARK_IN_AN_INSTANT_ZONE;
        }
        final Party party = player.getParty();
        if (SevenSignsDungeon.holds(player) || ((party != null) && party.isInDimensionalRift())) {
            return MessageKey.BOOKMARK_NO_SAVING_HERE;
        }
        if (Breath.isHeld(player)) {
            return MessageKey.BOOKMARK_UNDER_WATER;
        }
        return NO_SAVE_ZONES.stream().anyMatch(player::isInsideZone) || isInForbiddenPlace(player)
                ? MessageKey.BOOKMARK_NO_SAVING_HERE
                : null;
    }

    private static MessageKey refusalOfState(Player player) {
        if (player.isInCombat()) {
            return MessageKey.BOOKMARK_IN_BATTLE;
        }
        if (SiegeSides.shown(player) != null) {
            return MessageKey.BOOKMARK_IN_SIEGE;
        }
        if (Duels.isEngaged(player)) {
            return MessageKey.BOOKMARK_IN_DUEL;
        }
        if (player.isFlying()) {
            return MessageKey.BOOKMARK_WHILE_FLYING;
        }
        if (OlympiadMatches.isInArena(player)) {
            return MessageKey.BOOKMARK_IN_THE_OLYMPIAD;
        }
        if (player.isParalyzed()) {
            return MessageKey.BOOKMARK_WHILE_PARALYZED;
        }
        return player.isDead() ? MessageKey.BOOKMARK_WHILE_DEAD : null;
    }

    private static boolean isInForbiddenPlace(Player player) {
        return player.isInsideZone(ZoneId.NO_BOOKMARK) || Vehicle.isAboard(player);
    }

    private static void tell(Player player, MessageKey message) {
        player.getPort().emit(MessageShown.of(message));
    }
}
