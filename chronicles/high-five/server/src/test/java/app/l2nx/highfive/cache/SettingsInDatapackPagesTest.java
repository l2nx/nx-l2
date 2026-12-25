/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cache;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.config.SettingsOnPages;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

/** A number that stands in a page and in a setting would tell players something else once the setting is changed. */
@ResourceLock("ServerConfig")
class SettingsInDatapackPagesTest {
    private static final Pattern NAME = Pattern.compile("%l2nx[^%]+%");
    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    /** Those of a list, and what a clan loses with its hall. */
    private static final Pattern OTHER_NUMBER = Pattern.compile("\\b\\d{1,2}\\. |up to\\s+1000 points\\s+can be lost");

    static final List<String> PAGES = List.of(
            "data/html/default/31688-5.htm",
            "data/html/default/31688-7.htm",
            "data/html/default/32377-3.htm",
            "data/html/default/32513-3.htm",
            "data/html/default/32514-3.htm",
            "data/html/default/32515-3.htm",
            "data/html/default/32516-3.htm",
            "data/html/default/32549-2.htm",
            "data/html/fortress/foreman-castlereport.htm",
            "data/html/fortress/logistics-rewards.htm",
            "data/html/fortress/logistics-supplylvl.htm",
            "data/html/olympiad/noble_desc1c.htm",
            "data/html/olympiad/noble_desc1e.htm",
            "data/html/olympiad/olympiad_buffs.htm",
            "data/html/seven_signs/desc_14.htm",
            "data/html/seven_signs/desc_15.htm",
            "data/html/seven_signs/desc_18.htm",
            "data/html/seven_signs/desc_2.htm",
            "data/html/seven_signs/festival/desc_2.htm",
            "data/html/seven_signs/festival/desc_3.htm",
            "data/html/seven_signs/festival/festival_2b.htm",
            "data/html/seven_signs/signs_33_dawn_fee.htm",
            "data/html/seven_signs/signs_33_dawn_no.htm",
            "data/html/signboard/pvp_signboard.htm",
            "data/html/undergroundColiseum/32377-1.htm",
            "data/html/undergroundColiseum/32491-1.htm",
            "data/html/undergroundColiseum/32513-1.htm",
            "data/html/undergroundColiseum/32514-1.htm",
            "data/html/undergroundColiseum/32515-1.htm",
            "data/html/undergroundColiseum/32516-1.htm",
            "data/html/undergroundColiseum/notEnoughMembers.htm",
            "data/lang/es/data/scripts/village_master/ClanMaster/9000-14.htm",
            "data/lang/es/data/scripts/village_master/ClanMaster/9000-14g.htm",
            "data/lang/es/data/scripts/village_master/ClanMaster/9000-14h.htm",
            "data/lang/es/data/scripts/village_master/ClanMaster/9000-14i.htm",
            "data/lang/es/data/scripts/village_master/ClanMaster/9000-14j.htm",
            "data/lang/es/data/scripts/village_master/ClanMaster/9000-14k.htm",
            "data/lang/ru/data/scripts/village_master/ClanMaster/9000-14.htm",
            "data/lang/ru/data/scripts/village_master/ClanMaster/9000-14g.htm",
            "data/lang/ru/data/scripts/village_master/ClanMaster/9000-14h.htm",
            "data/lang/ru/data/scripts/village_master/ClanMaster/9000-14i.htm",
            "data/lang/ru/data/scripts/village_master/ClanMaster/9000-14j.htm",
            "data/lang/ru/data/scripts/village_master/ClanMaster/9000-14k.htm",
            "data/scripts/ai/areas/Gracia/AI/NPC/AbyssGaze/32539-2.htm",
            "data/scripts/ai/areas/Gracia/AI/NPC/AbyssGaze/32539-4.htm",
            "data/scripts/ai/areas/Gracia/AI/NPC/EkimusMouth/32537-3.htm",
            "data/scripts/ai/areas/Gracia/AI/NPC/EkimusMouth/32537-4.htm",
            "data/scripts/ai/others/FortressSiegeManager/FortressSiegeManager-04.html",
            "data/scripts/ai/others/FortressSiegeManager/FortressSiegeManager-06.html",
            "data/scripts/ai/others/FortressSiegeManager/FortressSiegeManager-15.html",
            "data/scripts/ai/others/SteelCitadelTeleport/32376-02a.htm",
            "data/scripts/conquerablehalls/BanditStronghold/35437-23.htm",
            "data/scripts/conquerablehalls/BanditStronghold/35437-24.htm",
            "data/scripts/conquerablehalls/RainbowSpringsChateau/35603-09.htm",
            "data/scripts/conquerablehalls/RainbowSpringsChateau/35604-08.htm",
            "data/scripts/conquerablehalls/WildBeastReserve/35627-23.htm",
            "data/scripts/conquerablehalls/WildBeastReserve/35627-24.htm",
            "data/scripts/quests/Q00697_DefendTheHallOfErosion/32603-03.html",
            "data/scripts/quests/Q00698_BlockTheLordsEscape/32603-02.html",
            "data/scripts/quests/Q00698_BlockTheLordsEscape/32603-03.html",
            "data/scripts/village_master/ClanMaster/9000-04.htm",
            "data/scripts/village_master/ClanMaster/9000-13.htm",
            "data/scripts/village_master/ClanMaster/9000-14.htm",
            "data/scripts/village_master/ClanMaster/9000-14g.htm",
            "data/scripts/village_master/ClanMaster/9000-14h.htm",
            "data/scripts/village_master/ClanMaster/9000-14i.htm",
            "data/scripts/village_master/ClanMaster/9000-14j.htm",
            "data/scripts/village_master/ClanMaster/9000-14k.htm",
            "data/scripts/village_master/ClanMaster/9000-16.htm");

    private static final File ROOT = ServerConfig.DATAPACK_ROOT;
    private static Map<String, String> pages;

    @BeforeAll
    static void read() throws IOException {
        ServerConfig.DATAPACK_ROOT = new File(".").getCanonicalFile();
        pages = new PageReader(true)
                .read(new File(ServerConfig.DATAPACK_ROOT, "data"))
                .namingSettings();
    }

    @AfterAll
    static void restore() {
        ServerConfig.DATAPACK_ROOT = ROOT;
    }

    @Test
    void pages_shouldTakeTheirNumbersFromTheSettings() {
        assertThat(pages).containsOnlyKeys(PAGES);
    }

    @Test
    void settings_shouldEachStandOnSomePage() {
        final Set<String> named = pages.values().stream()
                .flatMap(page -> NAME.matcher(page).results())
                .map(MatchResult::group)
                .map(name -> name.substring(1, name.length() - 1))
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(named).containsExactlyInAnyOrderElementsOf(SettingsOnPages.names());
    }

    @ParameterizedTest
    @FieldSource("PAGES")
    void page_shouldNotHoldTheNumberItselfAsWell(String path) {
        final String page = pages.get(path);
        final String text = OTHER_NUMBER
                .matcher(NAME.matcher(TAG.matcher(page).replaceAll(" ")).replaceAll(""))
                .replaceAll(" ");

        assertThat(NAME.matcher(page).results().map(name -> SettingsOnPages.fill(name.group())))
                .isNotEmpty()
                .allSatisfy(number ->
                        // "Top 100%" of a table of ranks is no setting.
                        assertThat(text).doesNotContainPattern("\\b" + number + "\\b(?!%)"));
    }
}
