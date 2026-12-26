/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.cursedweapon.CursedWeaponSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.repository.item.CursedWeaponRepository;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Whenever the server dies, a character has a cursed weapon with all that comes with it or nothing of it. */
@ResourceLock("GameSettings.ITEM")
@ResourceLock("GameSettings.CURSED_WEAPON")
@ResourceLock("ServerConfig")
class CursedWeaponFallJdbcTest extends CharacterLoopFixture {
    private static final int KARMA = 9_999_999;
    private static final int KARMA_BEFORE = 1_000;
    private static final int KARMA_AFTER_THE_DEATH = 750;
    private static final int KILLS_BEFORE = 2;

    private final File datapackRoot = ServerConfig.DATAPACK_ROOT;
    private final ChangedSetting<CursedWeaponSettings> allowed =
            ChangedSetting.of(GameSettings.CURSED_WEAPON, "enabled=true");

    @TempDir
    private Path datapack;

    private UUID characterId;
    private CursedWeapon weapon;

    @BeforeEach
    void giveTheWeapon() throws IOException {
        Files.writeString(Files.createDirectories(datapack.resolve("data")).resolve("CursedWeapons.xml"), """
            <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="%s">
              <item id="%d" name="Cursed" skillId="1">
                <disapearChance val="-1"/>
                <dropRate val="1"/>
                <duration val="300"/>
                <durationLost val="3"/>
                <stageKills val="10"/>
              </item>
            </list>
            """.formatted(
                        new File("data/xsd/CursedWeapons.xsd").toURI(), STONE_ID));
        final Skill skill = mock(Skill.class);
        when(skills.getSkill(anyInt(), anyInt())).thenReturn(skill);

        characterId = storedCharacter();
        JDBC.sql("UPDATE characters SET karma = ?, pk_kills = 0 WHERE id = ?")
                .params(KARMA, characterId)
                .update();
        JDBC.sql("DELETE FROM cursed_weapons").update();
        JDBC.sql("""
            INSERT INTO cursed_weapons (
                item_template_id, character_id, holder_karma, holder_pk_kills, kill_count, ends_at)
            VALUES (?, ?, ?, ?, 0, ?)""")
                .params(
                        STONE_ID,
                        characterId,
                        KARMA_BEFORE,
                        KILLS_BEFORE,
                        WorldLoopExtension.WALL_START.plus(Duration.ofDays(1)).atOffset(ZoneOffset.UTC))
                .update();
        final CursedWeaponsManager weapons = new CursedWeaponsManager(
                data.repository(CursedWeaponRepository.class),
                characterRows,
                itemRows,
                mock(ItemManager.class),
                TRANSACTIONS,
                data.template(),
                queries);
        // Only for the weapons: everything else reads the real datapack.
        ServerConfig.DATAPACK_ROOT = datapack.toFile();
        WorldLoopExtension.runInPass(weapons::init);
        restoreTheDatapack();
        // The fixture has a stand-in for the manager.
        final CursedWeaponsManager bridge = CursedWeaponsManager.getInstance();
        doAnswer(_ -> {
                    weapons.joinMove();
                    return null;
                })
                .when(bridge)
                .joinMove();
        doAnswer(call -> {
                    weapons.endWithoutHolder(call.getArgument(0), call.getArgument(1));
                    return null;
                })
                .when(bridge)
                .endWithoutHolder(any(), anyInt());
        weapon = WorldLoopExtension.callInPass(() -> weapons.getCursedWeapon(STONE_ID));
    }

    @AfterEach
    void restoreTheDatapack() {
        ServerConfig.DATAPACK_ROOT = datapackRoot;
        allowed.close();
    }

    @Test
    void dropIt_shouldTakeTheWeaponAndItsCurseInOneSave() {
        final Player holder = login(characterId);
        WorldLoopExtension.runInPass(() -> weapon.setPlayer(holder));
        assertThat(stored()).isEqualTo(new Curse(1, 1, KARMA, 0));

        WorldLoopExtension.runInPass(() -> {
            weapon.dropIt(mock(Npc.class));
            // As the last step of a death does.
            Karma.set(holder, KARMA_AFTER_THE_DEATH);
        });

        assertSavedWhole(new Curse(0, 0, KARMA_AFTER_THE_DEATH, KILLS_BEFORE));
    }

    @Test
    void endOfLife_shouldTakeTheWeaponAndItsCurseInOneSave_whenTheHolderIsNotInTheWorld() {
        WorldLoopExtension.runInPass(weapon::endOfLife);

        assertSavedWhole(new Curse(0, 0, KARMA_BEFORE, KILLS_BEFORE));
        assertThat(WorldLoopExtension.callInPass(weapon::isActivated)).isFalse();
    }

    private void assertSavedWhole(Curse after) {
        // Whoever has not been saved is saved now, each on its own.
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().saveAll(() -> {}));
        while (!executor.isEmpty()) {
            // The writes are free to overtake each other: the newest first finds a row that goes by itself.
            executor.pollLast().run();
            assertThat(stored()).as("what a dying server would leave").isIn(new Curse(1, 1, KARMA, 0), after);
            WorldLoopExtension.passAfter(Duration.ZERO);
        }
        assertThat(stored()).isEqualTo(after);
    }

    private Curse stored() {
        return JDBC.sql("""
            SELECT
                (SELECT count(*) FROM cursed_weapons),
                (SELECT count(*) FROM items WHERE owner_id = characters.id AND item_template_id = ?),
                karma, pk_kills
            FROM characters WHERE id = ?""")
                .params(STONE_ID, characterId)
                .query((row, _) -> new Curse(row.getInt(1), row.getInt(2), row.getInt(3), row.getInt(4)))
                .single();
    }

    private record Curse(int weaponsInPlay, int weaponsHeld, int karma, int pkKills) {}
}
