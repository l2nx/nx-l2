/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import lombok.Builder;

public record HeroesShown(List<HeroView> heroes) implements ViewEvent {
    public static HeroesShown now() {
        return new HeroesShown(Hero.getInstance().getHeroes().values().stream()
                .map(HeroView::of)
                .toList());
    }

    /**
     * @param clan {@code null} without one, like the alliance
     * @param times that they became a hero
     */
    @Builder(toBuilder = true)
    public record HeroView(
            String name, int classId, String clan, int clanCrest, String alliance, int allianceCrest, int times) {
        private static HeroView of(StatSet hero) {
            return HeroView.builder()
                    .name(hero.getString(Olympiad.CHAR_NAME))
                    .classId(hero.getInt(Olympiad.CLASS_ID))
                    .clan(hero.getString(Hero.CLAN_NAME, null))
                    .clanCrest(hero.getInt(Hero.CLAN_CREST, 0))
                    .alliance(hero.getString(Hero.ALLY_NAME, null))
                    .allianceCrest(hero.getInt(Hero.ALLY_CREST, 0))
                    .times(hero.getInt(Hero.COUNT))
                    .build();
        }
    }
}
