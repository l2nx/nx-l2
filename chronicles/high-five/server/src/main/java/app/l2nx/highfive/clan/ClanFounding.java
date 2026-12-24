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
package app.l2nx.highfive.clan;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.clan.StoredClan;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.HeldRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.util.Names;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

/** Founds clans: one is known to the world only once it is stored, with its founder in it. */
@Component
@SingleWriter
public class ClanFounding {
    private static final int LEAST_LEVEL = 10;
    private static final int LONGEST_NAME = 16;

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static ClanFounding instance;

    // Names and founders of clans whose row is being inserted: a second founding waits for none of them.
    private final Set<String> names = new HashSet<>();
    private final Set<Integer> founders = new HashSet<>();

    private final CharacterRepository characters;
    private final IdentityRegistry registry;
    private final BackgroundQueries queries;

    public ClanFounding(CharacterRepository characters, IdentityRegistry registry, BackgroundQueries queries) {
        this.characters = characters;
        this.registry = registry;
        this.queries = queries;
        instance = this;
    }

    /** For callers that are no beans. */
    public static ClanFounding getInstance() {
        WorldPartition.assertOwner();
        return instance;
    }

    /** Their clan is being stored: they belong to it already, and may join no other. */
    public boolean isFounding(Player player) {
        WorldPartition.assertOwner();
        return founders.contains(player.getObjectId());
    }

    /** @param founded whether the player leads the new clan; they are told why not */
    public void found(Player founder, String name, Consumer<Boolean> founded) {
        WorldPartition.assertOwner();
        final MessageShown refusal = refusal(founder, name);
        if (refusal != null) {
            founder.tell(refusal);
            founded.accept(false);
            return;
        }

        names.add(name.toLowerCase(Locale.ROOT));
        founders.add(founder.getObjectId());
        final int clanId = IdManager.getInstance().getNextId();
        final ClanRow row = ClanRow.builder()
                .id(registry.assignId(clanId))
                .name(name)
                .leaderCharacterId(founder.getCharacterId())
                .build();
        final Consumer<Boolean> answer = stored -> {
            names.remove(name.toLowerCase(Locale.ROOT));
            founders.remove(founder.getObjectId());
            if (stored) {
                enter(founder, clanId, row);
            } else {
                IdManager.getInstance().releaseId(clanId);
                founder.tell(MessageKey.YOU_HAVE_FAILED_TO_CREATE_A_CLAN);
            }
            founded.accept(stored);
        };
        HeldRows.change(
                queries,
                "Clan " + name + " of " + founder.getCharacterId(),
                Set.of(founder.getCharacterId()),
                () -> {
                    // Has left the world or joined another clan while something else was stored for them.
                    if (!isInTheWorld(founder) || (founder.getClanId() != 0)) {
                        answer.accept(false);
                        return null;
                    }
                    return () -> characters.foundClan(row);
                },
                answer);
    }

    private static boolean isInTheWorld(Player player) {
        return World.getPlayer(player.getObjectId()) == player;
    }

    /** @return {@code null} when the player may found a clan of this name */
    private MessageShown refusal(Player founder, String name) {
        if (founder.getLevel() < LEAST_LEVEL) {
            return MessageShown.of(MessageKey.YOU_DO_NOT_MEET_THE_CRITERIA_IN_ORDER_TO_CREATE_A_CLAN);
        }
        if ((founder.getClanId() != 0) || founders.contains(founder.getObjectId())) {
            return MessageShown.of(MessageKey.YOU_HAVE_FAILED_TO_CREATE_A_CLAN);
        }
        if (ClockBridge.wallMillis() < founder.getClanCreateExpiryTime()) {
            return MessageShown.of(MessageKey.YOU_MUST_WAIT_10_DAYS_BEFORE_CREATING_A_NEW_CLAN);
        }
        if (!Names.isPlain(name) || (name.length() < 2)) {
            return MessageShown.of(MessageKey.CLAN_NAME_IS_INVALID);
        }
        if (name.length() > LONGEST_NAME) {
            return MessageShown.of(MessageKey.CLAN_NAME_S_LENGTH_IS_INCORRECT);
        }
        return (ClanTable.getInstance().getClanByName(name) != null) || names.contains(name.toLowerCase(Locale.ROOT))
                ? alreadyExists(name)
                : null;
    }

    private static MessageShown alreadyExists(String name) {
        return MessageShown.builder(MessageKey.S1_ALREADY_EXISTS).text(name).build();
    }

    /** Who leaves the game while it is stored is saved for the last time after this, as a member. */
    private static void enter(Player founder, int clanId, ClanRow row) {
        final Clan clan = new Clan(clanId, row.id(), row.name());
        final ClanMember leader = new ClanMember(clan, founder);
        clan.setLeader(leader);
        founder.setClan(clan);
        leader.setPlayer(isInTheWorld(founder) ? founder : null);
        ClanTable.getInstance()
                .add(
                        clan,
                        StoredClan.builder()
                                .row(row)
                                .privileges(List.of())
                                .subPledges(List.of())
                                .skills(List.of())
                                .wars(List.of())
                                .members(List.of())
                                .build());
        ClanWindows.show(founder);
        RelationUpdates.changedBothWays(founder);
        founder.tell(MessageKey.YOUR_CLAN_HAS_BEEN_CREATED);
    }
}
