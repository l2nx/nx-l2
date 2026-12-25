/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.hellbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ServerValuesFixture;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RATES")
class HellboundTest {
    private final Hellbound hellbound = new Hellbound();
    private final List<Object> facts = new ArrayList<>();
    private final ChangedSetting<RatesSettings> rateSettings =
            ChangedSetting.of(GameSettings.RATES, "hellbound.trust-gained=2", "hellbound.trust-lost=0.5");
    private MockedStatic<DomainEvents> events;

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        events = mockStatic(DomainEvents.class);
        events.when(() -> DomainEvents.publish(any())).thenAnswer(call -> facts.add(call.getArgument(0)));
    }

    @AfterEach
    void tearDown() {
        events.close();
        rateSettings.close();
    }

    @ParameterizedTest(name = "level {0}, {1} points: level {2}, trust {3}")
    @CsvSource({
        "1, 100, 1, 200",
        "2, 100, 2, 300200",
        "2, -100, 2, 300000",
        "1, 149999, 1, 299998",
        "1, 150000, 2, 300000",
        "1, 900000, 2, 300000",
        "4, 900000, 4, 1010000",
        "11, 100, 11, 4000200",
        "0, 100, 0, 0"
    })
    void addTrust_shouldStayInItsLevel_orRaiseIt(int level, long points, int levelAfter, long trustAfter) {
        WorldLoopExtension.runInPass(() -> {
            hellbound.setLevel(level);
            facts.clear();

            hellbound.addTrust(points);

            assertThat(hellbound.level()).isEqualTo(levelAfter);
            assertThat(hellbound.trust()).isEqualTo(trustAfter);
        });
        assertThat(facts)
                .isEqualTo(level == levelAfter ? List.of() : List.of(new HellboundLevelChanged(level, levelAfter)));
    }

    @Test
    void addTrust_shouldTakeByItsOwnRate() {
        WorldLoopExtension.runInPass(() -> {
            hellbound.setLevel(1);
            hellbound.addTrustUnrated(1_000);

            hellbound.addTrust(-100);

            assertThat(hellbound.trust()).isEqualTo(950);
        });
    }

    @ParameterizedTest(name = "trust {0} at level 3, then level {1}: trust {2}")
    @CsvSource({"700000, 5, 1010000", "700000, 4, 1000000", "700000, 2, 300000", "700000, 0, 0", "700000, 11, 4000000"})
    void setLevel_shouldBringTheTrustIntoTheLevel_andTellTheWorldOnce(long trust, int level, long trustAfter) {
        WorldLoopExtension.runInPass(() -> {
            hellbound.setLevel(3);
            hellbound.addTrustUnrated(trust - hellbound.trust());
            facts.clear();

            hellbound.setLevel(level);
            hellbound.setLevel(level);

            assertThat(hellbound.trust()).isEqualTo(trustAfter);
        });
        assertThat(facts).containsExactly(new HellboundLevelChanged(3, level));
    }

    @ParameterizedTest
    @CsvSource({"-1", "12"})
    void setLevel_shouldRefuseALevelThatIsNot(int level) {
        WorldLoopExtension.runInPass(
                () -> assertThatIllegalArgumentException().isThrownBy(() -> hellbound.setLevel(level)));
    }
}
