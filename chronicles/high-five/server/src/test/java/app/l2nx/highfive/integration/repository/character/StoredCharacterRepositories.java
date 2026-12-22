/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.character.repository.StoredCharacterRepository;
import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.CharacterItemReuseRepository;
import app.l2nx.highfive.repository.character.CharacterMacroRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumItemRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterQuestRepository;
import app.l2nx.highfive.repository.character.CharacterRebirthRepository;
import app.l2nx.highfive.repository.character.CharacterRecipeRepository;
import app.l2nx.highfive.repository.character.CharacterRecipeShopRepository;
import app.l2nx.highfive.repository.character.CharacterRecommendationRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.CharacterSkillRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.CharacterTeleportBookmarkRepository;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import app.l2nx.highfive.repository.character.CharacterVariableRepository;
import app.l2nx.highfive.repository.forum.BbsFavoriteRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlayPartyMemberRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlaySettingRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeItemRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.SummonSkillSaveRepository;
import app.l2nx.highfive.repository.social.CharacterContactRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

public final class StoredCharacterRepositories {
    private StoredCharacterRepositories() {}

    public static StoredCharacterRepository of(
            JdbcClient jdbc, JdbcTemplate template, IdentityRegistry registry, PlayerTable<?, ?>... tables) {
        final SpringDataJdbc data = SpringDataJdbc.over(template.getDataSource());
        return new StoredCharacterRepository(
                new CharacterRepository(jdbc, registry, data.template()),
                data.repository(CharacterSubclassRepository.class),
                data.repository(CharacterSkillRepository.class),
                data.repository(CharacterMacroRepository.class),
                data.repository(CharacterShortcutRepository.class),
                List.of(tables),
                data.repository(CharacterTeleportBookmarkRepository.class),
                data.repository(CharacterRecipeRepository.class),
                data.repository(CharacterRecipeShopRepository.class),
                data.repository(CharacterPremiumItemRepository.class),
                data.repository(CharacterItemReuseRepository.class),
                data.repository(CharacterVariableRepository.class),
                data.repository(CharacterQuestRepository.class),
                data.repository(CharacterRecommendationRepository.class),
                data.repository(CharacterSkillSaveRepository.class),
                data.repository(CharacterPremiumRepository.class),
                data.repository(AccountVariableRepository.class),
                data.repository(CharacterTransmogRepository.class),
                data.repository(CharacterRebirthRepository.class),
                data.repository(CharacterContactRepository.class),
                data.repository(CharacterRelationRepository.class),
                new ItemRepository(jdbc, registry, data.template(), new PetRepository(jdbc, registry)),
                data.repository(CharacterSummonRepository.class),
                data.repository(SummonSkillSaveRepository.class),
                data.repository(CharacterInstanceTimeRepository.class),
                data.repository(OfflineTradeRepository.class),
                data.repository(OfflineTradeItemRepository.class),
                data.repository(CharacterOfflinePlaySettingRepository.class),
                data.repository(CharacterOfflinePlayPartyMemberRepository.class),
                data.repository(BbsFavoriteRepository.class));
    }
}
