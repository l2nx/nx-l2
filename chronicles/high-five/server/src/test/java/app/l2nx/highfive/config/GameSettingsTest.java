/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.boot.settings.MovedSettings;
import app.l2nx.boot.settings.MovedSettings.Moved;
import app.l2nx.boot.settings.Setting;
import app.l2nx.highfive.schedule.RecurrenceSchedule;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class GameSettingsTest {
    @Nested
    class Defaults {
        static Stream<Setting<?>> settings() {
            return Stream.of(GameSettings.RELOADABLE, GameSettings.OF_THE_START)
                    .flatMap(List::stream)
                    // The old file held times of skills that were switched off.
                    .filter(setting -> setting != GameSettings.SKILL_TIMES)
                    // The old file held no factor.
                    .filter(setting -> setting != GameSettings.CLASS_BALANCE);
        }

        /** Whoever never touched the old file gets the server they had, or is told what has changed. */
        @ParameterizedTest
        @MethodSource("settings")
        void defaults_shouldBeWhatTheOldFilesHeld(Setting<?> setting) {
            final Map<String, String> shipped = ofTheOldFiles().stream()
                    .filter(moved -> moved.name().startsWith(setting.prefix() + "."))
                    .collect(Collectors.toMap(
                            Moved::name, moved -> moved.byDefault().replace("\\n", "\n"), (one, _) -> one));
            assertThat(shipped).isNotEmpty();
            // Another test may have put its own value into the constant.
            final Record expected = Setting.of(setting.get().getClass()).get();

            final Object actual = new Binder(new MapConfigurationPropertySource(shipped))
                    .bind(setting.prefix(), expected.getClass())
                    .get();

            assertThat(actual)
                    .usingRecursiveComparison()
                    .withEqualsForType((one, other) -> one.pattern().equals(other.pattern()), Pattern.class)
                    .withEqualsForType(
                            (one, other) -> one.toString().equals(other.toString()), RecurrenceSchedule.class)
                    .isEqualTo(expected);
        }

        private static List<Moved> ofTheOldFiles() {
            return MovedSettings.read(GameSettings.class.getClassLoader(), GameSettings.MOVED)
                    .all();
        }
    }

    @Nested
    class Limits {
        /** A time of nothing would let work begin again in every pass, or a start fail without a word of the reason. */
        @ParameterizedTest
        @ValueSource(
                strings = {
                    "l2nx.character.creation.level=0",
                    "l2nx.character.deletion.after=-1d",
                    "l2nx.clan-hall-siege.fame.amount=-1",
                    "l2nx.class-balance.xp.archmagician=2",
                    "l2nx.flood-protection.craft=-1s",
                    "l2nx.game.hardware-id.check-delay=-1s",
                    "l2nx.game.restart.scheduled.countdown=-1s",
                    "l2nx.game.restart.under-load.interval=0",
                    "l2nx.fortress.max-supply-level=22",
                    "l2nx.fortress.tribute-every=0s",
                    "l2nx.geo.weights.near-wall=0",
                    "l2nx.gracia.destruction.open-for=-1h",
                    "l2nx.gracia.erosion-defence.undead-interval=0",
                    "l2nx.gracia.erosion-defence.undead-interval=25h",
                    "l2nx.gracia.heart-defence.devourer-interval=0",
                    "l2nx.gracia.heart-defence.devourer-interval=13h",
                    "l2nx.gracia.heart-defence.devourer-delay=-1s",
                    "l2nx.gracia.heart-defence.devourer-delay=3h",
                    "l2nx.item.max-adena=-2",
                    "l2nx.loot.raid-rights.lasts=-1s",
                    "l2nx.olympiad.match.length=0",
                    "l2nx.olympiad.match.teleport-after=-1s",
                    "l2nx.olympiad.points.divider-classed=0",
                    "l2nx.olympiad.points.max-per-match=10001",
                    "l2nx.olympiad.points.start=10001",
                    "l2nx.olympiad.points.weekly=10001",
                    "l2nx.olympiad.schedule.length=10m",
                    "l2nx.olympiad.schedule.validation=-1h",
                    "l2nx.olympiad.schedule.week=0",
                    "l2nx.pvp.anti-feed.interval=-1s",
                    "l2nx.pvp.drop.min-murders=-1",
                    "l2nx.pvp.flag.after-innocent=-1s",
                    "l2nx.raid-boss.antharas.gathering=-1m",
                    "l2nx.raid-boss.antharas.gathering=25h",
                    "l2nx.raid-boss.beleth.min-players=-1",
                    "l2nx.raid-boss.core.respawn=-1h",
                    "l2nx.raid-boss.orfen.respawn-spread=-1h",
                    "l2nx.raid-boss.ranking.top-ten=100",
                    "l2nx.raid-boss.valakas.gathering=25h",
                    "l2nx.rates.xp=-1",
                    "l2nx.rates.karma-lost=0",
                    "l2nx.rates.manor=10001",
                    "l2nx.rates.drop.adena-gap.from=15",
                    "l2nx.rates.murderer-loss.chance=101",
                    "l2nx.seven-signs.certificate.bundle=0",
                    "l2nx.seven-signs.festival.chests-at=19m",
                    "l2nx.underground-coliseum.length=0",
                    "l2nx.underground-coliseum.resurrection-delay=-1s",
                    "l2nx.teleport.load-limit=-1s"
                })
        void read_shouldRefuseWhatTheGameCannotWorkWith(String line) {
            final String[] written = line.split("=");
            final StandardEnvironment environment = new StandardEnvironment();
            environment
                    .getPropertySources()
                    .addFirst(new MapPropertySource("operator", Map.of(written[0], written[1])));

            assertThatThrownBy(() -> GameSettings.check(environment))
                    .hasStackTraceContaining(written[0].substring(written[0].lastIndexOf('.') + 1));
        }
    }
}
