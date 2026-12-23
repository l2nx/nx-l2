/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.clan.ClanDepartures;
import app.l2nx.highfive.clan.ClanDissolution;
import app.l2nx.highfive.clan.ClanMemberPairs;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.managers.AirShipManager;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.clan.ClanNoticeRepository;
import app.l2nx.highfive.repository.clan.ClanRankPrivilegeRepository;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.repository.clan.ClanSkillRepository;
import app.l2nx.highfive.repository.clan.ClanSubPledgeRepository;
import app.l2nx.highfive.repository.clan.ClanWarRepository;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.MockedStatic;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.TransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

/** A clan with an officer in the game and a member away, on a database whose writes run one at a time. */
abstract class ClanLoopFixture extends CharacterLoopFixture {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    static final int RANK = 5;

    ClanTable table;
    ClanDepartures departures;
    ClanMemberPairs pairs;
    ClanDissolution dissolution;
    CharacterRepository characters;
    UUID clanId;
    UUID officerId;
    UUID memberId;
    Player officer;
    String memberName;

    /** The member leads a subunit and is to become the leader of the clan. */
    @BeforeEach
    void storeClan() {
        List.of(
                        AirShipManager.class,
                        CastleManager.class,
                        CHSiegeManager.class,
                        ClanHallAuctionManager.class,
                        ClanHallTable.class,
                        SiegeManager.class)
                .forEach(type -> bound.add(bind(type)));
        characters = inTransactions(new CharacterRepository(JDBC, registry, DATA.template()));
        table = new ClanTable(
                DATA.repository(ClanRepository.class),
                DATA.repository(ClanNoticeRepository.class),
                DATA.repository(ClanRankPrivilegeRepository.class),
                new ClanSkillRepository(JDBC),
                DATA.repository(ClanSubPledgeRepository.class),
                DATA.repository(ClanWarRepository.class),
                mock(CastleStateRepository.class),
                characters,
                DATA.template(),
                registry,
                WorldLoopExtension.callInPass(PlayerPersistenceManager::getInstance));
        departures = new ClanDepartures(characters, queries);
        pairs = new ClanMemberPairs(characters, queries);
        dissolution = new ClanDissolution(DATA.repository(ClanRepository.class), queries);

        clanId = insertClan();
        officerId = storedCharacter();
        memberId = storedCharacter();
        JDBC.sql("UPDATE characters SET clan_id = ? WHERE id IN (?, ?)")
                .params(clanId, officerId, memberId)
                .update();
        JDBC.sql("UPDATE clans SET reputation_score = 1000, new_leader_character_id = ? WHERE id = ?")
                .params(memberId, clanId)
                .update();
        JDBC.sql("INSERT INTO clan_rank_privileges (clan_id, power_grade, privilege_mask) VALUES (?, ?, ?)")
                .params(clanId, RANK, ClanAccess.REMOVE_MEMBER.getMask())
                .update();
        JDBC.sql("INSERT INTO clan_subpledges (clan_id, pledge_type, name, leader_character_id)"
                        + " VALUES (?, 100, 'Guard', ?)")
                .params(clanId, memberId)
                .update();
        memberName = JDBC.sql("SELECT name FROM characters WHERE id = ?")
                .param(memberId)
                .query(String.class)
                .single();
        WorldLoopExtension.runInPass(table::load);
        officer = enter(officerId);
    }

    private static <T> MockedStatic<T> bind(Class<T> type) {
        return bind(type, mock(type));
    }

    // As Spring does it: the statements of one method commit together.
    private static CharacterRepository inTransactions(CharacterRepository repository) {
        final ProxyFactory proxy = new ProxyFactory(repository);
        proxy.setProxyTargetClass(true);
        final TransactionManager transactions = new DataSourceTransactionManager(DATA_SOURCE);
        proxy.addAdvice(new TransactionInterceptor(transactions, new AnnotationTransactionAttributeSource()));
        return (CharacterRepository) proxy.getProxy();
    }

    Player enter(UUID characterId) {
        final Player player = login(characterId);
        WorldLoopExtension.runInPass(() -> {
            WorldPartition.loadedCharacters().entered(characterId, player);
            if (player.getClan() != null) {
                clan().getClanMember(player.getObjectId()).setPlayer(player);
            }
        });
        return player;
    }

    Clan clan() {
        return table.getClan(registry.handleOf(clanId));
    }

    static boolean is(String question, UUID id) {
        return JDBC.sql(question).param(id).query(Boolean.class).single();
    }

    static void saveAll() {
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().saveAll(() -> {}));
    }
}
