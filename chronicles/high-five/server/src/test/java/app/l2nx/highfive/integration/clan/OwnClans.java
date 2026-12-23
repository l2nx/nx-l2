/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.clan;

import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.clan.ClanNoticeRepository;
import app.l2nx.highfive.repository.clan.ClanRankPrivilegeRepository;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.repository.clan.ClanSkillRepository;
import app.l2nx.highfive.repository.clan.ClanSubPledgeRepository;
import app.l2nx.highfive.repository.clan.ClanWarRepository;
import app.l2nx.highfive.repository.clan.model.ClanNotice;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The clans of one test. {@link ClanTable#load} reads and cleans up whole tables, and other tests write to them at the
 * same time: the table given here finds only the clans added.
 */
@RequiredArgsConstructor
public final class OwnClans {
    private final SpringDataJdbc data;
    private final JdbcClient jdbc;
    private final Set<UUID> ids = new HashSet<>();

    public UUID add(UUID clanId) {
        ids.add(clanId);
        return clanId;
    }

    public ClanTable table(
            CharacterRepository characters, IdentityRegistry registry, PlayerPersistenceManager persistence) {
        final ClanRepository clans = own(ClanRepository.class, ClanRow::id);
        doReturn(0).when(clans).clearAllianceLeftovers();
        final ClanSkillRepository storedSkills = new ClanSkillRepository(jdbc);
        final ClanSkillRepository skills = mock(ClanSkillRepository.class, delegatesTo(storedSkills));
        doAnswer(_ -> own(storedSkills.findAll(), row -> row.id().clanId()))
                .when(skills)
                .findAll();
        return new ClanTable(
                clans,
                own(ClanNoticeRepository.class, ClanNotice::clanId),
                own(ClanRankPrivilegeRepository.class, row -> row.id().clanId()),
                skills,
                own(ClanSubPledgeRepository.class, row -> row.id().clanId()),
                own(ClanWarRepository.class, row -> row.id().clanId()),
                mock(CastleStateRepository.class),
                characters,
                data.template(),
                registry,
                persistence);
    }

    private <R, T extends ListCrudRepository<R, ?>> T own(Class<T> type, Function<R, UUID> clanId) {
        final T stored = data.repository(type);
        final T own = mock(type, delegatesTo(stored));
        doAnswer(_ -> own(stored.findAll(), clanId)).when(own).findAll();
        return own;
    }

    private <R> List<R> own(List<R> rows, Function<R, UUID> clanId) {
        return rows.stream().filter(row -> ids.contains(clanId.apply(row))).toList();
    }
}
