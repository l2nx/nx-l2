/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.offline;

import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlaySetting;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterOfflinePlaySettingRepository
        extends ListCrudRepository<CharacterOfflinePlaySetting, CharacterOfflinePlaySetting.Key> {
    @Query("""
        SELECT character_id, entry_type, target_id FROM character_offline_play_settings
        WHERE character_id = :characterId
        ORDER BY id\
        """)
    List<CharacterOfflinePlaySetting> findAllByCharacterId(UUID characterId);
}
