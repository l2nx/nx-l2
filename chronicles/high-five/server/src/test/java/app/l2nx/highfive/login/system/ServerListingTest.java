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
package app.l2nx.highfive.login.system;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.config.ListingSettings;
import app.l2nx.highfive.config.ServerType;
import app.l2nx.highfive.login.ListingAttribute;
import app.l2nx.highfive.login.ListingStatus;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class ServerListingTest {
    private ListingSettings settings =
            new ListingSettings(Set.of(ServerType.NORMAL, ServerType.TEST), 18, true, 500, true);
    private final ServerListing listing = new ServerListing(() -> settings);

    @Nested
    class Full {
        @Test
        void full_shouldDescribeTheWholeEntry_fromTheConfiguration() {
            final Map<ListingAttribute, Integer> actual = listing.full();

            assertThat(actual)
                    .isEqualTo(Map.of(
                            ListingAttribute.SQUARE_BRACKET, 1,
                            ListingAttribute.TYPE, 0x05,
                            ListingAttribute.STATUS, ListingStatus.GM_ONLY.code(),
                            ListingAttribute.AGE, 18,
                            ListingAttribute.MAX_PLAYERS, 500));
        }

        @Test
        void full_shouldCarryTheRuntimeStatus_whenTheServerGoesDown() {
            listing.close();

            final Map<ListingAttribute, Integer> actual = listing.full();

            assertThat(actual).containsEntry(ListingAttribute.STATUS, ListingStatus.DOWN.code());
        }
    }

    @Nested
    class ByCommand {
        @Test
        void whatAGameMasterSets_shouldOutliveAReload_andTheRestShouldFollowIt() {
            listing.setMaxPlayers(10);
            listing.setType(0x02);
            settings = new ListingSettings(Set.of(ServerType.FREE), 15, false, 2_000, false);

            assertThat(listing.getMaxPlayers()).isEqualTo(10);
            assertThat(listing.getType()).isEqualTo(0x02);
            assertThat(listing.getAge()).isEqualTo(15);
        }
    }

    @Nested
    class Reopen {
        @Test
        void reopen_shouldShowTheStatusOfTheSettings_whenNobodyHasSetAnother() {
            listing.close();

            listing.reopen();

            assertThat(listing.getStatus()).isEqualTo(ListingStatus.GM_ONLY);
        }

        @ParameterizedTest
        @EnumSource(names = {"AUTO", "GM_ONLY"})
        void reopen_shouldShowWhatAGameMasterHasSet(ListingStatus set) {
            listing.setStatus(set);
            listing.close();

            listing.reopen();

            assertThat(listing.getStatus()).isEqualTo(set);
        }

        @Test
        void aStatusSetByAGameMaster_shouldOpenTheServer_whileItGoesDown() {
            listing.close();

            listing.setStatus(ListingStatus.AUTO);

            assertThat(listing.getStatus()).isEqualTo(ListingStatus.AUTO);
        }
    }

    @Nested
    class AgeCode {
        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({"0, 0", "15, 15", "18, 18", "12, 0"})
        void ageCode_shouldKeepOnlyTheAgesTheListKnows(int age, int expected) {
            assertThat(ServerListing.ageCode(age)).isEqualTo(expected);
        }
    }
}
