/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.config.ConquerableHallSiegeConfig;
import app.l2nx.highfive.data.holders.SiegableHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SiegableHallData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.LegacyValues;
import app.l2nx.highfive.repository.residence.ClanHallFunctionRepository;
import app.l2nx.highfive.repository.residence.SiegableClanHallStateRepository;
import app.l2nx.highfive.repository.residence.model.ClanHallFunctionRow;
import app.l2nx.highfive.repository.residence.model.SiegableClanHallState;
import app.l2nx.highfive.repository.siege.ClanHallSiegeAttackerRepository;
import app.l2nx.highfive.repository.siege.FlagWarAttackerMemberRepository;
import app.l2nx.highfive.repository.siege.FlagWarAttackerRepository;
import app.l2nx.highfive.repository.siege.RainbowSpringsAttackerRepository;
import app.l2nx.highfive.repository.siege.model.ClanHallSiegeAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * @author BiggBoss
 */
@Slf4j
@Component
@SingleWriter
public class CHSiegeManager {
    private static CHSiegeManager instance;

    private Map<Integer, SiegableHall> conquerableHalls = Map.of();

    // The rows the load read, by hall: they answer for the parts a hall's siege engine holds until it has one.
    private Map<Integer, StoredSiegableHall> stored = Map.of();

    private final SiegableClanHallStateRepository stateRepository;
    private final ClanHallFunctionRepository functionRepository;
    private final ClanHallSiegeAttackerRepository attackerRepository;
    private final FlagWarAttackerRepository flagWarAttackerRepository;
    private final FlagWarAttackerMemberRepository flagWarMemberRepository;
    private final RainbowSpringsAttackerRepository rainbowSpringsAttackerRepository;
    private final JdbcAggregateOperations template;

    public CHSiegeManager(
            SiegableClanHallStateRepository stateRepository,
            ClanHallFunctionRepository functionRepository,
            ClanHallSiegeAttackerRepository attackerRepository,
            FlagWarAttackerRepository flagWarAttackerRepository,
            FlagWarAttackerMemberRepository flagWarMemberRepository,
            RainbowSpringsAttackerRepository rainbowSpringsAttackerRepository,
            JdbcAggregateOperations template) {
        this.stateRepository = stateRepository;
        this.functionRepository = functionRepository;
        this.attackerRepository = attackerRepository;
        this.flagWarAttackerRepository = flagWarAttackerRepository;
        this.flagWarMemberRepository = flagWarMemberRepository;
        this.rainbowSpringsAttackerRepository = rainbowSpringsAttackerRepository;
        this.template = template;
        instance = this;
    }

    /** Reads the siegable hall tables once; the rows read become the first saved-rows of each hall's aggregate. */
    @StartupPass
    public void loadClanHalls() {
        WorldPartition.assertOwner();
        final Map<Integer, SiegableClanHallState> states = stateRepository.findAll().stream()
                .collect(Collectors.toMap(SiegableClanHallState::clanHallId, Function.identity()));
        final Map<Integer, List<ClanHallFunctionRow>> functions = functionRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().clanHallId()));
        final Map<Integer, List<ClanHallSiegeAttacker>> attackers = attackerRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().clanHallId()));
        final Map<Integer, List<FlagWarAttacker>> flagWarAttackers = flagWarAttackerRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().clanHallId()));
        final Map<Integer, List<FlagWarAttackerMember>> flagWarMembers = flagWarMemberRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().clanHallId()));
        final List<RainbowSpringsAttacker> rainbowSpringsAttackers = rainbowSpringsAttackerRepository.findAll();

        final Int2ObjectMap<SiegableHall> loaded = new Int2ObjectLinkedOpenHashMap<>();
        final Map<Integer, StoredSiegableHall> loadedRows = new LinkedHashMap<>();
        for (SiegableHallTemplate hallTemplate : SiegableHallData.getInstance().getHalls()) {
            final int id = hallTemplate.id();
            final SiegableClanHallState state = states.get(id);
            final StoredSiegableHall rows = StoredSiegableHall.builder()
                    .state(state)
                    .functions(functions.getOrDefault(id, List.of()))
                    .attackers(attackers.getOrDefault(id, List.of()))
                    .flagWarAttackers(flagWarAttackers.getOrDefault(id, List.of()))
                    .flagWarMembers(flagWarMembers.getOrDefault(id, List.of()))
                    .rainbowSpringsAttackers(
                            id == ClanHallSiegeEngine.RAINBOW_SPRINGS ? rainbowSpringsAttackers : List.of())
                    .build();
            final StatSet set = new StatSet();
            set.set("id", id);
            set.set("name", hallTemplate.name());
            set.set(
                    "ownerId",
                    (state == null) || (state.ownerClanId() == null)
                            ? 0
                            : IdManager.getInstance().handleOf(state.ownerClanId()));
            set.set("desc", hallTemplate.description());
            set.set("location", hallTemplate.location());
            set.set("nextSiege", state == null ? 0 : LegacyValues.epochMillisOrZero(state.nextSiegeAt()));
            set.set("siegeLength", hallTemplate.siegeLength().toMillis());
            set.set("scheduleDays", hallTemplate.scheduleDays());
            set.set("scheduleMonths", hallTemplate.scheduleMonths());
            set.set("scheduleYears", hallTemplate.scheduleYears());
            set.set("siegeHour", hallTemplate.siegeHour());
            set.set("siegeMinute", hallTemplate.siegeMinute());
            final SiegableHall hall =
                    new SiegableHall(set, state == null ? null : state.siegeBeganAt(), rows.functions());
            hall.releaseUnloadedOwner();
            loaded.put(id, hall);
            loadedRows.put(id, rows);
            ClanHallTable.getInstance().addClanHall(hall);
        }

        conquerableHalls = Int2ObjectMaps.unmodifiable(loaded);
        stored = Map.copyOf(loadedRows);
        conquerableHalls.values().forEach(hall -> WorldPartition.writeBehind().register(aggregate(hall)));

        log.info("Loaded {} conquerable clan halls.", conquerableHalls.size());
    }

    /** Parts in parent-to-child order: the members reference their flag war attacker. */
    private ClanHallSiegeAggregate aggregate(SiegableHall hall) {
        final int id = hall.getId();
        final StoredSiegableHall rows = stored.get(id);
        final List<AggregatePart<?, ?>> parts = new ArrayList<>(List.of(
                part(
                        "siegable_clan_hall_states",
                        rows.state() == null ? List.of() : List.of(rows.state()),
                        hall::stateRows,
                        SiegableClanHallState::clanHallId,
                        () -> stateRepository.findById(id).stream().toList()),
                part(
                        "clan_hall_functions",
                        rows.functions(),
                        hall::functionRows,
                        ClanHallFunctionRow::id,
                        () -> functionRepository.findAllByClanHallId(id)),
                part(
                        "clan_hall_siege_attackers",
                        rows.attackers(),
                        () -> attackerRows(id),
                        ClanHallSiegeAttacker::id,
                        () -> attackerRepository.findAllByClanHallId(id)),
                part(
                        "siegable_hall_flag_war_attackers",
                        rows.flagWarAttackers(),
                        () -> findFlagWarAttackers(id),
                        FlagWarAttacker::id,
                        () -> flagWarAttackerRepository.findAllByClanHallId(id)),
                part(
                        "siegable_hall_flag_war_attacker_members",
                        rows.flagWarMembers(),
                        () -> flagWarMemberRows(id),
                        FlagWarAttackerMember::id,
                        () -> flagWarMemberRepository.findAllByClanHallId(id))));
        if (id == ClanHallSiegeEngine.RAINBOW_SPRINGS) {
            parts.add(part(
                    "rainbow_springs_attackers",
                    rows.rainbowSpringsAttackers(),
                    this::rainbowSpringsAttackerRows,
                    RainbowSpringsAttacker::clanId,
                    rainbowSpringsAttackerRepository::findAll));
        }

        return new ClanHallSiegeAggregate(hall.getPersistentId(), parts);
    }

    private <K, R> AggregatePart<K, R> part(
            String table, List<R> loaded, Supplier<List<R>> current, Function<R, K> key, Supplier<List<R>> stored) {
        return AggregatePart.keyed(table, loaded, current, key, new TemplatePartWriter<>(template), stored);
    }

    /** What the hall's siege engine holds; a hall without one keeps the rows the load read. */
    private <R> List<R> current(
            int clanHallId, Function<StoredSiegableHall, List<R>> loaded, Function<ClanHallSiegeEngine, List<R>> held) {
        final ClanHallSiegeEngine siege = conquerableHalls.get(clanHallId).getSiege();
        return siege == null ? loaded.apply(stored.get(clanHallId)) : held.apply(siege);
    }

    private List<ClanHallSiegeAttacker> attackerRows(int clanHallId) {
        return current(clanHallId, StoredSiegableHall::attackers, ClanHallSiegeEngine::attackerRows);
    }

    private List<FlagWarAttackerMember> flagWarMemberRows(int clanHallId) {
        return current(clanHallId, StoredSiegableHall::flagWarMembers, ClanHallSiegeEngine::flagWarMemberRows);
    }

    private List<RainbowSpringsAttacker> rainbowSpringsAttackerRows() {
        return current(
                ClanHallSiegeEngine.RAINBOW_SPRINGS,
                StoredSiegableHall::rainbowSpringsAttackers,
                ClanHallSiegeEngine::rainbowSpringsAttackerRows);
    }

    public Map<Integer, SiegableHall> getConquerableHalls() {
        WorldPartition.assertOwner();
        return conquerableHalls;
    }

    public SiegableHall getSiegableHall(int clanHall) {
        WorldPartition.assertOwner();
        return conquerableHalls.get(clanHall);
    }

    public SiegableHall getNearbyClanHall(Creature creature) {
        WorldPartition.assertOwner();
        return getNearbyClanHall(creature.getX(), creature.getY(), 10000);
    }

    public SiegableHall getNearbyClanHall(int x, int y, int maxDist) {
        WorldPartition.assertOwner();
        ClanHallZone zone = null;
        for (Entry<Integer, SiegableHall> ch : conquerableHalls.entrySet()) {
            zone = ch.getValue().getZone();
            if ((zone != null) && (zone.getDistanceToZone(x, y) < maxDist)) {
                return ch.getValue();
            }
        }

        return null;
    }

    public ClanHallSiegeEngine getSiege(Creature creature) {
        WorldPartition.assertOwner();
        final SiegableHall hall = getNearbyClanHall(creature);
        return hall == null ? null : hall.getSiege();
    }

    public void registerClan(Clan clan, SiegableHall hall, Player player) {
        WorldPartition.assertOwner();
        if (clan.getLevel() < ConquerableHallSiegeConfig.CHS_CLAN_MINLEVEL) {
            player.tell(ServerTextShown.builder(ServerText.CLAN_LEVEL_FOR_SIEGE)
                    .number(ConquerableHallSiegeConfig.CHS_CLAN_MINLEVEL)
                    .build());
        } else if (hall.isWaitingBattle()) {
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.THE_DEADLINE_TO_REGISTER_FOR_THE_SIEGE_OF_S1_HAS_PASSED);
            sm.text(hall.getName());
            player.tell(sm.build());
        } else if (hall.isInSiege()) {
            player.tell(
                    MessageKey
                            .THIS_IS_NOT_THE_TIME_FOR_SIEGE_REGISTRATION_AND_SO_REGISTRATION_AND_CANCELLATION_CANNOT_BE_DONE);
        } else if (hall.getOwnerId() == clan.getId()) {
            player.tell(MessageKey.CASTLE_OWNING_CLANS_ARE_AUTOMATICALLY_REGISTERED_ON_THE_DEFENDING_SIDE);
        } else if ((clan.getCastleId() != 0) || (clan.getHideoutId() != 0)) {
            player.tell(MessageKey.A_CLAN_THAT_OWNS_A_CASTLE_CANNOT_PARTICIPATE_IN_ANOTHER_SIEGE);
        } else if (hall.getSiege().checkIsAttacker(clan)) {
            player.tell(MessageKey.YOU_HAVE_ALREADY_REQUESTED_A_CASTLE_SIEGE);
        } else if (isClanParticipating(clan)) {
            player.tell(
                    MessageKey
                            .YOUR_APPLICATION_HAS_BEEN_DENIED_BECAUSE_YOU_HAVE_ALREADY_SUBMITTED_A_REQUEST_FOR_ANOTHER_CASTLE_SIEGE);
        } else if (hall.getSiege().getAttackerCount() >= ConquerableHallSiegeConfig.CHS_MAX_ATTACKERS) {
            player.tell(MessageKey.NO_MORE_REGISTRATIONS_MAY_BE_ACCEPTED_FOR_THE_ATTACKER_SIDE);
        } else {
            hall.addAttacker(clan);
        }
    }

    public void unRegisterClan(Clan clan, SiegableHall hall) {
        WorldPartition.assertOwner();
        if (!hall.isRegistering()) {
            return;
        }

        hall.removeAttacker(clan);
    }

    public boolean isClanParticipating(Clan clan) {
        WorldPartition.assertOwner();
        for (SiegableHall hall : conquerableHalls.values()) {
            if ((hall.getSiege() != null) && hall.getSiege().checkIsAttacker(clan)) {
                return true;
            }
        }

        return false;
    }

    /** @return the handles of the clans registered to attack the hall */
    public List<Integer> findSiegeAttackers(int clanHallId) {
        WorldPartition.assertOwner();
        return attackerRows(clanHallId).stream()
                .map(row -> IdManager.getInstance().handleOf(row.id().clanId()))
                .toList();
    }

    public List<FlagWarAttacker> findFlagWarAttackers(int clanHallId) {
        WorldPartition.assertOwner();
        return current(clanHallId, StoredSiegableHall::flagWarAttackers, ClanHallSiegeEngine::flagWarAttackerRows);
    }

    /** @return the handles of the members the clan sends into the hall's flag war */
    public List<Integer> findFlagWarMembers(int clanHallId, int clanId) {
        WorldPartition.assertOwner();
        final Optional<UUID> clan = ClanTable.getInstance().findPersistentId(clanId);
        return flagWarMemberRows(clanHallId).stream()
                .filter(row -> clan.isPresent() && row.id().clanId().equals(clan.get()))
                .map(row -> IdManager.getInstance().handleOf(row.id().characterId()))
                .toList();
    }

    /** @return the War Decrees each clan handed in, by clan handle */
    public Map<Integer, Long> findRainbowSpringsAttackers() {
        WorldPartition.assertOwner();
        final Map<Integer, Long> counts = new LinkedHashMap<>();
        rainbowSpringsAttackerRows()
                .forEach(row -> counts.put(IdManager.getInstance().handleOf(row.clanId()), row.warDecreeCount()));
        return counts;
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static CHSiegeManager getInstance() {
        WorldPartition.assertOwner();
        final CHSiegeManager current = instance;
        if (current == null) {
            throw new IllegalStateException("CHSiegeManager is used before the Spring context created it.");
        }
        return current;
    }
}
