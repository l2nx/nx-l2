/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ArmorType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.siege.CombatFlags;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EquipChecksTest {
    private static final int FORMAL_WEAR = 6_408;
    private static final int COMBAT_FLAG = 9_819;
    private static final int SWORD = 69;

    private final MockedStatic<FortSiegeManager> sieges = mockStatic(FortSiegeManager.class);
    private final FortSiegeManager siege = mock(FortSiegeManager.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Player player = mock(Player.class);
    private final Item item = mock(Item.class);

    @BeforeEach
    void setUp() {
        sieges.when(FortSiegeManager::getInstance).thenReturn(siege);
        when(player.getRace()).thenReturn(Race.HUMAN);
        when(player.getInventory()).thenReturn(inventory);
        when(item.getId()).thenReturn(SWORD);
    }

    @AfterEach
    void close() {
        sieges.close();
    }

    @ParameterizedTest(name = "a {0} and a {1}: {2}")
    @CsvSource({
        "HUMAN,SWORD,true",
        "KAMAEL,SWORD,true",
        "HUMAN,RAPIER,false",
        "KAMAEL,RAPIER,true",
        "ELF,CROSSBOW,false",
        "KAMAEL,CROSSBOW,true",
        "ORC,ANCIENTSWORD,false",
        "KAMAEL,ANCIENTSWORD,true",
        "HUMAN,NONE,true",
        "KAMAEL,NONE,false"
    })
    void admits_shouldLeaveTheWeaponsOfTheKamaelToThem_andGiveThemNoShield(
            Race race, WeaponType type, boolean admitted) {
        when(player.getRace()).thenReturn(race);
        holds(weapon(type));

        assertThat(admits()).isEqualTo(admitted);
        verify(player, times(admitted ? 0 : 1))
                .tell(MessageKey.YOU_DO_NOT_MEET_THE_REQUIRED_CONDITION_TO_EQUIP_THAT_ITEM);
    }

    /** Else nobody could take off what a change of the race or of a rule has made wrong. */
    @ParameterizedTest(name = "worn already: {0}, a game master: {1}")
    @CsvSource({"true,false", "false,true"})
    void admits_shouldAskNoRace_whenTheWeaponIsWornOrTheHandIsOfAGameMaster(boolean worn, boolean gameMaster) {
        when(item.isEquipped()).thenReturn(worn);
        when(player.isGM()).thenReturn(gameMaster);
        holds(weapon(WeaponType.RAPIER));

        assertThat(admits()).isTrue();
    }

    @ParameterizedTest(name = "a {0} and {1} armor: {2}")
    @CsvSource({"HUMAN,HEAVY,true", "HUMAN,MAGIC,true", "KAMAEL,LIGHT,true", "KAMAEL,HEAVY,false", "KAMAEL,MAGIC,false"
    })
    void admits_shouldLetAKamaelWearLightArmorOnly(Race race, ArmorType type, boolean admitted) {
        when(player.getRace()).thenReturn(race);
        final Armor armor = mock(Armor.class);
        when(armor.getBodyPart()).thenReturn(BodyPart.CHEST);
        when(armor.getItemType()).thenReturn(type);
        holds(armor);

        assertThat(admits()).isEqualTo(admitted);
    }

    @ParameterizedTest(name = "{0} slots, worn already: {1}")
    @CsvSource({"0,false,false", "0,true,true", "1,false,true"})
    void admits_shouldAskForASlotOfATalisman(int slots, boolean worn, boolean admitted) {
        final ItemTemplate talisman = mock(ItemTemplate.class);
        when(talisman.getBodyPart()).thenReturn(BodyPart.DECO);
        when(inventory.getTalismanSlots()).thenReturn(slots);
        when(item.isEquipped()).thenReturn(worn);
        holds(talisman);

        assertThat(admits()).isEqualTo(admitted);
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                refusal(
                        "a spell is being cast",
                        test -> when(test.player.isCastingNow()).thenReturn(true)),
                refusal(
                        "a spell is being cast beside another",
                        test -> when(test.player.isCastingSimultaneouslyNow()).thenReturn(true)),
                refusal(
                        "the item is a flag of a fortress siege",
                        test -> when(test.siege.isCombat(SWORD)).thenReturn(true)),
                refusal("a flag is carried", test -> WorldLoopExtension.runInPass(() -> CombatFlags.take(test.player))),
                refusal("a flag of a territory war is in the hand", test -> {
                    final Weapon flag = mock(Weapon.class);
                    when(flag.getId()).thenReturn(COMBAT_FLAG);
                    when(test.player.getActiveWeaponItem()).thenReturn(flag);
                }),
                refusal(
                        "the player rides",
                        test -> when(test.player.isMounted()).thenReturn(true)),
                refusal(
                        "the player is disarmed",
                        test -> when(test.player.isDisarmed()).thenReturn(true)),
                refusal(
                        "a cursed weapon is in the hand",
                        test -> WorldLoopExtension.runInPass(() -> CursedHolders.take(test.player, 8_190))));
    }

    private static Arguments refusal(String name, Consumer<EquipChecksTest> given) {
        return arguments(named(name, given));
    }

    /** Taking the weapon off is a change too: it would let go of a flag, or of a spell already paid for. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void admits_shouldRefuseToChangeTheWeapon(Consumer<EquipChecksTest> given) {
        when(item.isEquipped()).thenReturn(true);
        holds(weapon(WeaponType.SWORD));
        given.accept(this);

        assertThat(admits()).isFalse();
    }

    @Test
    void admits_shouldKeepTheFormalWearFromTheHolderOfACursedWeapon() {
        final Armor gown = mock(Armor.class);
        when(gown.getBodyPart()).thenReturn(BodyPart.ALLDRESS);
        when(item.getId()).thenReturn(FORMAL_WEAR);
        holds(gown);

        assertThat(admits()).isTrue();
        WorldLoopExtension.runInPass(() -> CursedHolders.take(player, 8_190));
        assertThat(admits()).isFalse();
    }

    private void holds(ItemTemplate template) {
        when(item.getTemplate()).thenReturn(template);
    }

    private static Weapon weapon(WeaponType type) {
        final Weapon weapon = mock(Weapon.class);
        when(weapon.getBodyPart()).thenReturn(BodyPart.R_HAND);
        when(weapon.getItemType()).thenReturn(type);
        return weapon;
    }

    private boolean admits() {
        return WorldLoopExtension.callInPass(() -> EquipChecks.admits(player, item));
    }
}
