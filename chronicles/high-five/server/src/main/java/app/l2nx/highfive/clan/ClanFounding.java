/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.util.Names;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/** Founds clans: one is known to the world only once its row is stored. */
@Slf4j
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

    private final ClanRepository clanRepository;
    private final JdbcAggregateOperations template;
    private final IdentityRegistry registry;
    private final BackgroundQueries queries;

    public ClanFounding(
            ClanRepository clanRepository,
            JdbcAggregateOperations template,
            IdentityRegistry registry,
            BackgroundQueries queries) {
        this.clanRepository = clanRepository;
        this.template = template;
        this.registry = registry;
        this.queries = queries;
        instance = this;
    }

    /** For callers that are no beans. */
    public static ClanFounding getInstance() {
        WorldPartition.assertOwner();
        return instance;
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

        final int founderId = founder.getObjectId();
        final int clanId = IdManager.getInstance().getNextId();
        final ClanRow row = ClanRow.builder()
                .id(registry.assignId(clanId))
                .name(name)
                .leaderCharacterId(founder.getCharacterId())
                .build();
        names.add(name.toLowerCase());
        founders.add(founderId);
        queries.run(
                () -> template.insert(row),
                WorldPartition::offer,
                stored -> {
                    names.remove(name.toLowerCase());
                    founders.remove(founderId);
                    final Player present = World.getPlayer(founderId);
                    if ((present == null) || (present.getClanId() != 0)) {
                        drop(clanId, stored.id());
                        founded.accept(false);
                        return;
                    }
                    founded(present, clanId, stored);
                    founded.accept(true);
                },
                failure -> {
                    names.remove(name.toLowerCase());
                    founders.remove(founderId);
                    IdManager.getInstance().releaseId(clanId);
                    final boolean taken = failure instanceof DuplicateKeyException;
                    if (!taken) {
                        log.error("Clan {} of {} not created", name, founderId, failure);
                    }
                    final Player present = World.getPlayer(founderId);
                    if (present != null) {
                        present.tell(
                                taken
                                        ? alreadyExists(name)
                                        : MessageShown.of(MessageKey.YOU_HAVE_FAILED_TO_CREATE_A_CLAN));
                    }
                    founded.accept(false);
                });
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
        return (ClanTable.getInstance().getClanByName(name) != null) || names.contains(name.toLowerCase())
                ? alreadyExists(name)
                : null;
    }

    private static MessageShown alreadyExists(String name) {
        return MessageShown.builder(MessageKey.S1_ALREADY_EXISTS).text(name).build();
    }

    // The founder left the world or joined another clan while the row was stored: the row goes again.
    private void drop(int clanId, UUID id) {
        queries.run(
                () -> {
                    clanRepository.deleteById(id);
                    return id;
                },
                WorldPartition::offer,
                deleted -> IdManager.getInstance().releaseId(clanId),
                failure -> log.error("Clan {} whose founder left was not deleted", id, failure));
    }

    private static void founded(Player founder, int clanId, ClanRow row) {
        final Clan clan = new Clan(clanId, row.id(), row.name());
        final ClanMember leader = new ClanMember(clan, founder);
        clan.setLeader(leader);
        founder.setClan(clan);
        leader.setPlayer(founder);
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
        founder.tell(MessageKey.YOUR_CLAN_HAS_BEEN_CREATED);
    }
}
