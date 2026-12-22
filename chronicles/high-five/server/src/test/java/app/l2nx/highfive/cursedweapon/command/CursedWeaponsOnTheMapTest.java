/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cursedweapon.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsListed;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsLocated;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
class CursedWeaponsOnTheMapTest {
    private static final int ZARICHE = 8190;
    private static final int AKAMANAH = 8689;

    private final Player player = mock(Player.class);
    private final CursedWeaponsManager weapons = mock(CursedWeaponsManager.class);
    private MockedStatic<CursedWeaponsManager> manager;

    @BeforeEach
    void bind() {
        manager = mockStatic(CursedWeaponsManager.class);
        manager.when(CursedWeaponsManager::getInstance).thenReturn(weapons);
    }

    @AfterEach
    void release() {
        manager.close();
    }

    @Test
    void list_shouldNameTheWeaponsThatHaveNotAppearedToo() {
        when(weapons.getCursedWeaponsIds()).thenReturn(Set.of(ZARICHE));

        new ListCursedWeaponsHandler().handle(player, ListCursedWeapons.INSTANCE);

        verify(player).tell(new CursedWeaponsListed(List.of(ZARICHE)));
    }

    @Test
    void locate_shouldShowOnlyWhatHasAppeared() {
        final List<CursedWeapon> all =
                List.of(weapon(ZARICHE, true, true, new Location(1, 2, 3)), weapon(AKAMANAH, false, false, null));
        when(weapons.getCursedWeapons()).thenReturn(all);

        new LocateCursedWeaponsHandler().handle(player, LocateCursedWeapons.INSTANCE);

        verify(player).tell(new CursedWeaponsLocated(List.of(new CursedWeaponsLocated.Place(ZARICHE, true, 1, 2, 3))));
    }

    @Test
    void locate_shouldAnswerNothing_whileNoneHasAppeared() {
        final List<CursedWeapon> all =
                List.of(weapon(ZARICHE, false, false, null), weapon(AKAMANAH, true, false, null));
        when(weapons.getCursedWeapons()).thenReturn(all);

        new LocateCursedWeaponsHandler().handle(player, LocateCursedWeapons.INSTANCE);

        verify(player, never()).tell(any(ViewEvent.class));
    }

    private static CursedWeapon weapon(int id, boolean appeared, boolean held, Location at) {
        final CursedWeapon weapon = mock(CursedWeapon.class);
        when(weapon.getItemId()).thenReturn(id);
        when(weapon.isActive()).thenReturn(appeared);
        when(weapon.isActivated()).thenReturn(held);
        when(weapon.getWorldPosition()).thenReturn(at);
        return weapon;
    }
}
