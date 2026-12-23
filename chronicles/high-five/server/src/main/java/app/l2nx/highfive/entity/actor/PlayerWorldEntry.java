/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.entity.actor;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.action.view.ActionsListed;
import app.l2nx.highfive.block.Blocks;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.character.view.WorldEntered;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.clan.view.ClanDetails;
import app.l2nx.highfive.clan.view.ClanSkillsShown;
import app.l2nx.highfive.clan.view.ClanStatusShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.RestartPoints;
import app.l2nx.highfive.combat.view.StatusIconsShown;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.config.custom.ScreenWelcomeMessageConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.sql.AnnouncementsTable;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.data.xml.EnchantItemGroupsData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.IllegalActionPunishmentType;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.LanguageWindow;
import app.l2nx.highfive.inventory.view.StorageLimitsShown;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.DimensionalRiftManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.PcCafePointsManager;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.managers.ServerRestartManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.variables.AccountVariables;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.movement.view.Turned;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.holders.ClientHardwareInfoHolder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExNotifyPremiumItem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowContactList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.LeaveWorld;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ValidateLocation;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.script.OldScriptEvents;
import app.l2nx.highfive.shortcut.Macros;
import app.l2nx.highfive.shortcut.view.ShortcutsShown;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.skill.view.CooldownsShown;
import app.l2nx.highfive.subclass.Subclasses;
import app.l2nx.highfive.taskmanagers.GameTimeTaskManager;
import app.l2nx.highfive.teleport.Bookmarks;
import app.l2nx.highfive.vitality.Recommendations;
import app.l2nx.highfive.vitality.Vitality;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import java.net.Inet4Address;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public final class PlayerWorldEntry {
    private static final int TRACE_HWINFO_MAX = 10_000;

    // Least recently used trace goes first, so a stream of new routes cannot grow the map without bound.
    private static final LinkedHashMap<String, ClientHardwareInfoHolder> TRACE_HWINFO =
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, ClientHardwareInfoHolder> eldest) {
                    return size() > TRACE_HWINFO_MAX;
                }
            };

    private PlayerWorldEntry() {}

    public static void enter(Player player, List<Inet4Address> route) {
        WorldPartition.assertOwner();
        if (player.hasEnteredWorld()) {
            return;
        }

        try {
            enterWorld(player, route);
        } finally {
            player.clearStoredWorldEntry();
            // A failed step after the spawn leaves the player in the world: writers waiting for it decide by the world.
            if (World.getPlayer(player.getObjectId()) == player) {
                IdManager.getInstance()
                        .findId(player.getObjectId())
                        .ifPresent(id -> WorldPartition.loadedCharacters().entered(id, player));
                PlayerLifecycles.current().entered(player);
            }
        }
    }

    /**
     * The windows of an entry that show the player to its own client. Nobody else learns of it and nothing outside the player
     * changes, so a character that never enters can go through them ({@code LoginWarmUp}).
     */
    public static void showWindows(Player player) {
        WorldPartition.assertOwner();
        showItself(player);
        showWhatItHas(player);
        QuestLog.show(player);
        showItsStanding(player);
        showWhatItCanDo(player);
    }

    private static void showItself(Player player) {
        player.getPort().emit(new WorldEntered(ZonedDateTime.now(ClockBridge.wallClock())));
        player.getPort().emit(OwnStateShown.of(player));
    }

    private static void showWhatItHas(Player player) {
        Macros.show(player);
        player.getInventory().showFirst();
        Bookmarks.show(player);
        player.getPort().emit(ShortcutsShown.of(player));
        player.tell(ActionsListed.ALL);
    }

    private static void showItsStanding(Player player) {
        player.updateEffectIcons();
        player.getPort().emit(StatusIconsShown.of(player));
        player.tell(StorageLimitsShown.of(player));
        player.tell(Subclasses.shown(player));
        Friendships.getInstance().show(player);
        Blocks.getInstance().show(player);
    }

    private static void showWhatItCanDo(Player player) {
        player.sendSkillList();
        player.tell(CooldownsShown.of(player));
        if (PlayerConfig.NEVIT_ENABLED) {
            Recommendations.show(player);
        }
        player.sendPacket(new ExShowContactList(player));
    }

    private static void enterWorld(Player player, List<Inet4Address> route) {
        final GameClient client = player.getClient();

        // The legacy client state and hardware-info comparison read each hop as unsigned octets.
        final int[][] tracert = new int[route.size()][];
        for (int i = 0; i < tracert.length; i++) {
            final byte[] octets = route.get(i).getAddress();
            tracert[i] = new int[octets.length];
            for (int j = 0; j < octets.length; j++) {
                tracert[i][j] = octets[j] & 0xFF;
            }
        }

        final List<String> addresses =
                route.stream().map(Inet4Address::getHostAddress).toList();
        LoginService.getInstance().reportRoute(client.getAccountId(), addresses);
        client.setClientTracert(tracert);

        showItself(player);

        if (GeneralConfig.RESTORE_PLAYER_INSTANCE) {
            player.setInstanceId(InstanceManager.getInstance().getPlayer(player.getObjectId()));
        } else {
            final int instanceId = InstanceManager.getInstance().getPlayer(player.getObjectId());
            if (instanceId > 0) {
                InstanceManager.getInstance().getInstance(instanceId).removePlayer(player.getObjectId());
            }
        }

        if (!player.isGM()) {
            player.updatePvpTitleAndColor(false);
        } else {
            gmStartupProcess:
            {
                if (GeneralConfig.GM_STARTUP_BUILDER_HIDE
                        && AdminData.getInstance().hasAccess("admin_hide", player.getAccessLevel())) {
                    player.setHiding(true);
                    player.sendSysMessage("hide is default for builder.");
                    player.sendSysMessage("FriendAddOff is default for builder.");
                    player.sendSysMessage("whisperoff is default for builder.");

                    // It isn't recommend to use the below custom L2J GMStartup functions together with retail-like
                    // GMStartupBuilderHide, so breaking the process at that stage.
                    break gmStartupProcess;
                }

                if (GeneralConfig.GM_STARTUP_INVULNERABLE
                        && AdminData.getInstance().hasAccess("admin_invul", player.getAccessLevel())) {
                    player.setInvul(true);
                }

                if (GeneralConfig.GM_STARTUP_INVISIBLE
                        && AdminData.getInstance().hasAccess("admin_invisible", player.getAccessLevel())) {
                    player.setInvisible(true);
                }

                if (GeneralConfig.GM_STARTUP_SILENCE
                        && AdminData.getInstance().hasAccess("admin_silence", player.getAccessLevel())) {
                    player.setSilenceMode(true);
                }

                if (GeneralConfig.GM_STARTUP_DIET_MODE
                        && AdminData.getInstance().hasAccess("admin_diet", player.getAccessLevel())) {
                    player.setDietMode(true);
                    player.refreshOverloaded();
                }
            }

            if (GeneralConfig.GM_STARTUP_AUTO_LIST
                    && AdminData.getInstance().hasAccess("admin_gmliston", player.getAccessLevel())) {
                GmListTable.getInstance().addGm(player, false);
            } else {
                GmListTable.getInstance().addGm(player, true);
            }

            final List<Skill> skills = new ArrayList<>(0);
            if (GeneralConfig.GM_GIVE_SPECIAL_SKILLS) {
                skills.addAll(SkillTreeData.getInstance().getGMSkillTree().values());
            }
            if (GeneralConfig.GM_GIVE_SPECIAL_AURA_SKILLS) {
                skills.addAll(SkillTreeData.getInstance().getGMAuraSkillTree().values());
            }
            Skills.grant(player, SkillSource.GAME_MASTER, skills);
        }

        if (player.getCurrentHp() < 0.5) {
            player.vitals().setDead(true);
        }

        boolean showClanNotice = false;

        final Clan clan = player.getClan();
        if (clan != null) {
            player.tell(ClanSkillsShown.of(clan));
            notifyClanMembers(player);

            notifySponsorOrApprentice(player);

            final AuctionableHall clanHall = ClanHallTable.getInstance().getClanHallByOwner(clan);
            if ((clanHall != null) && !clanHall.getPaid()) {
                final MessageShownBuilder sm = MessageShown.builder(
                        MessageKey
                                .PAYMENT_FOR_YOUR_CLAN_HALL_HAS_NOT_BEEN_MADE_PLEASE_MAKE_PAYMENT_TO_YOUR_CLAN_WAREHOUSE_BY_S1_TOMORROW);
                sm.number(clanHall.getLease());
                player.tell(sm.build());
            }

            for (Siege siege : SiegeManager.getInstance().getSieges()) {
                if (!siege.isInProgress()) {
                    continue;
                }

                if (siege.checkIsAttacker(clan)) {
                    player.setSiegeState((byte) 1);
                    player.setSiegeSide(siege.getCastle().getResidenceId());
                } else if (siege.checkIsDefender(clan)) {
                    player.setSiegeState((byte) 2);
                    player.setSiegeSide(siege.getCastle().getResidenceId());
                }
            }

            for (FortSiege siege : FortSiegeManager.getInstance().getSieges()) {
                if (!siege.isInProgress()) {
                    continue;
                }

                if (siege.checkIsAttacker(clan)) {
                    player.setSiegeState((byte) 1);
                    player.setSiegeSide(siege.getFort().getResidenceId());
                } else if (siege.checkIsDefender(clan)) {
                    player.setSiegeState((byte) 2);
                    player.setSiegeSide(siege.getFort().getResidenceId());
                }
            }

            for (SiegableHall hall :
                    CHSiegeManager.getInstance().getConquerableHalls().values()) {
                if (!hall.isInSiege()) {
                    continue;
                }

                if (hall.isRegistered(clan)) {
                    player.setSiegeState((byte) 1);
                    player.setSiegeSide(hall.getId());
                    player.setInHideoutSiege(true);
                }
            }

            ClanWindows.show(player);
            player.tell(new ClanStatusShown(clan.getLeaderId(), ClanDetails.of(clan)));

            if (clan.getCastleId() > 0) {
                final Castle castle = CastleManager.getInstance().getCastleByOwner(clan);
                if (castle != null) {
                    castle.giveResidentialSkills(player);
                }
            }

            if (clan.getFortId() > 0) {
                final Fort fort = FortManager.getInstance().getFortByOwner(clan);
                if (fort != null) {
                    fort.giveResidentialSkills(player);
                }
            }

            showClanNotice = clan.isNoticeEnabled();
        }

        if (TerritoryWarManager.getInstance().getRegisteredTerritoryId(player) > 0) {
            if (TerritoryWarManager.getInstance().isTWInProgress()) {
                player.setSiegeState((byte) 1);
            }

            player.setSiegeSide(TerritoryWarManager.getInstance().getRegisteredTerritoryId(player));
        }

        SevenSigns.getInstance().giveSkillOfStrife(player);

        if (PlayerConfig.ENABLE_VITALITY && PlayerConfig.RECOVER_VITALITY_ON_RECONNECT) {
            final float points = (RatesConfig.RATE_RECOVERY_ON_RECONNECT
                            * (ClockBridge.wallMillis() - PlayTimes.previousAccessOf(player)))
                    / 60000;
            if (points > 0) {
                Vitality.recoverAway(player, points);
            }
        }

        showWhatItHas(player);

        QuestLog.open(player);
        OldScriptEvents.enter(player);

        if (FactionSystemConfig.FACTION_SYSTEM_ENABLED) {
            final PlayerAppearance appearance = player.getAppearance();
            if (player.isGood()) {
                appearance.setNameColor(FactionSystemConfig.FACTION_GOOD_NAME_COLOR);
                appearance.setTitleColor(FactionSystemConfig.FACTION_GOOD_NAME_COLOR);
                player.tell(ServerTextShown.builder(ServerText.FACTION_WELCOME)
                        .text(player.getName())
                        .text(FactionSystemConfig.FACTION_GOOD_TEAM_NAME)
                        .build());
                player.tell(ScreenTextShown.builder(ServerText.FACTION_WELCOME, Duration.ofSeconds(10))
                        .text(player.getName())
                        .text(FactionSystemConfig.FACTION_GOOD_TEAM_NAME)
                        .build());
                player.updateUserInfo(); // for seeing self name color
            } else if (player.isEvil()) {
                appearance.setNameColor(FactionSystemConfig.FACTION_EVIL_NAME_COLOR);
                appearance.setTitleColor(FactionSystemConfig.FACTION_EVIL_NAME_COLOR);
                player.tell(ServerTextShown.builder(ServerText.FACTION_WELCOME)
                        .text(player.getName())
                        .text(FactionSystemConfig.FACTION_EVIL_TEAM_NAME)
                        .build());
                player.tell(ScreenTextShown.builder(ServerText.FACTION_WELCOME, Duration.ofSeconds(10))
                        .text(player.getName())
                        .text(FactionSystemConfig.FACTION_EVIL_TEAM_NAME)
                        .build());
                player.updateUserInfo(); // for seeing self name color
            }
        }

        QuestLog.show(player);
        if (PlayerConfig.PLAYER_SPAWN_PROTECTION > 0) {
            player.setSpawnProtection(true);
        }

        player.spawnMe(player.getX(), player.getY(), player.getZ());
        player.tell(Turned.of(player));

        if (player.isCursedWeaponEquipped()) {
            CursedWeaponsManager.getInstance()
                    .getCursedWeapon(player.getCursedWeaponEquippedId())
                    .cursedOnLogin();
        }

        showItsStanding(player);
        MessageShownBuilder sm = MessageShown.builder(MessageKey.YOUR_FRIEND_S1_JUST_LOGGED_IN);
        sm.text(player.getName());
        for (int id : FriendLists.of(player)) {
            final WorldObject obj = World.findObject(id);
            if (obj != null) {
                obj.tell(sm.build());
            }
        }

        player.tell(MessageKey.WELCOME_TO_THE_WORLD_OF_LINEAGE_II);

        SevenSigns.getInstance().sendCurrentPeriodMsg(player);
        AnnouncementsTable.getInstance().showAnnouncements(player);

        if ((ServerConfig.SERVER_RESTART_SCHEDULE_ENABLED) && (ServerConfig.SERVER_RESTART_SCHEDULE_MESSAGE)) {
            ChatService.notice(
                    player,
                    ChatType.BATTLEFIELD,
                    "[SERVER]",
                    "Next restart is scheduled at "
                            + ServerRestartManager.getInstance().getNextRestartTime() + ".");
        }

        final boolean asksForLanguage = LanguageWindow.offer(player);
        if (showClanNotice && !asksForLanguage) {
            final HtmlDialog notice = new HtmlDialog();
            notice.setFile(player, "data/html/clanNotice.htm");
            notice.replace("%clan_name%", player.getClan().getName());
            final String text = player.getClan().getNotice();
            notice.replace("%notice_text%", text == null ? null : text.replaceAll("(\r\n|\n)", "<br>"));
            notice.refuseActions();
            player.showHtml(notice);
        } else if (GeneralConfig.SERVER_NEWS && !asksForLanguage) {
            final String serverNews = HtmCache.getInstance().getHtm(player, "data/html/servnews.htm");
            if (serverNews != null) {
                player.showHtml(new HtmlDialog(serverNews));
            }
        }

        if (PlayerConfig.PETITIONING_ALLOWED) {
            PetitionManager.getInstance().checkPetitionMessages(player);
        }

        if (player.isAlikeDead()) {
            // No broadcast needed since the player will already spawn dead to others.
            player.getPort().emit(RestartPoints.offer(player));
        }

        player.onPlayerEnter();

        player.getInventory().settleWithRunes();

        showWhatItCanDo(player);
        try (Snapshot<Item> items = ScratchBuffers.empty()) {
            player.getInventory()
                    .collectItems(items, i -> i.isTimeLimitedItem() || (i.isShadowItem() && i.isEquipped()));
            for (Item i : items) {
                if (i.isTimeLimitedItem()) {
                    i.scheduleLifeTimeTask();
                }

                if (i.isShadowItem() && i.isEquipped()) {
                    i.decreaseMana(false);
                }
            }

            items.clear();
            player.getWarehouse().collectItems(items, Item::isTimeLimitedItem);
            for (Item i : items) {
                i.scheduleLifeTimeTask();
            }

            items.clear();
            // Not of the pet whose body still lies in the world: that one has its own time.
            final Summon summon = player.getSummon();
            player.getInventory()
                    .collectItems(
                            items,
                            i -> (i.getPet() != null)
                                    && ((summon == null) || (summon.getControlObjectId() != i.getObjectId())));
            for (Item i : items) {
                Pet.endWhenItsBodyIsGone(player, i);
            }
        }

        if (DimensionalRiftManager.getInstance()
                .checkIfInRiftZone(player.getX(), player.getY(), player.getZ(), false)) {
            DimensionalRiftManager.getInstance().teleportToWaitingRoom(player);
        }

        if (player.getClanJoinExpiryTime() > ClockBridge.wallMillis()) {
            player.tell(
                    MessageKey
                            .YOU_HAVE_RECENTLY_BEEN_DISMISSED_FROM_A_CLAN_YOU_ARE_NOT_ALLOWED_TO_JOIN_ANOTHER_CLAN_FOR_24_HOURS);
        }

        if (player.getInventory().getItemByItemId(9819) != null) {
            final Fort fort = FortManager.getInstance().getFort(player);
            if (fort != null) {
                FortSiegeManager.getInstance().dropCombatFlag(player, fort.getResidenceId());
            } else {
                Items.charge(ItemProcessType.DESTROY, player, 9819, 1, null);
            }
        }

        if (!player.isGM() && player.isInsideZone(ZoneId.SIEGE) && (SiegeSides.here(player) != SiegeSide.DEFENDER)) {
            player.teleToLocation(TeleportWhereType.TOWN);
        }

        if (PlayerConfig.OVER_ENCHANT_PROTECTION && !player.isGM()) {
            boolean punish = false;
            try (Snapshot<Item> overEnchanted = ScratchBuffers.empty()) {
                player.getInventory().collectItems(overEnchanted, EnchantItemGroupsData.getInstance()::isOverEnchanted);
                for (Item item : overEnchanted) {
                    log.info("Over-enchanted (+{}) {} has been removed from {}", item.getEnchantLevel(), item, player);
                    ItemTransfers.take(ItemProcessType.DESTROY, player, item, item.getCount(), null);
                    punish = true;
                }
            }

            if (punish && (PlayerConfig.OVER_ENCHANT_PUNISHMENT != IllegalActionPunishmentType.NONE)) {
                player.tell(ServerText.OVER_ENCHANTED_ITEMS);
                player.tell(ServerText.RESPECT_THE_RULES);
                player.tell(ScreenTextShown.of(ServerText.OVER_ENCHANTED_ITEMS, Duration.ofSeconds(6)));
                PunishmentManager.handleIllegalPlayerAction(
                        player, player.getName() + " has over-enchanted items.", PlayerConfig.OVER_ENCHANT_PUNISHMENT);
            }
        }

        if ((player.getInventory().getItemByItemId(8190) != null) && !player.isCursedWeaponEquipped()) {
            Items.charge(ItemProcessType.DESTROY, player, 8190, 1, null);
        }

        if ((player.getInventory().getItemByItemId(8689) != null) && !player.isCursedWeaponEquipped()) {
            Items.charge(ItemProcessType.DESTROY, player, 8689, 1, null);
        }

        WorldMail.getInstance().onWorldEntered(player);

        if (ScreenWelcomeMessageConfig.WELCOME_MESSAGE_ENABLED) {
            player.tell(ScreenLineShown.of(
                    ScreenWelcomeMessageConfig.WELCOME_MESSAGE_TEXT,
                    Duration.ofMillis(ScreenWelcomeMessageConfig.WELCOME_MESSAGE_TIME)));
        }

        final int birthday = player.checkBirthDay();
        if (birthday == 0) {
            player.tell(MessageKey.HAPPY_BIRTHDAY_ALEGRIA_HAS_SENT_YOU_A_BIRTHDAY_GIFT);
        } else if (birthday != -1) {
            sm = MessageShown.builder(
                    MessageKey
                            .THERE_ARE_S1_DAYS_REMAINING_UNTIL_YOUR_BIRTHDAY_ON_YOUR_BIRTHDAY_YOU_WILL_RECEIVE_A_GIFT_THAT_ALEGRIA_HAS_CAREFULLY_PREPARED);
            sm.text(Integer.toString(birthday));
            player.tell(sm.build());
        }

        if (player.hasPremiumItems()) {
            player.sendPacket(ExNotifyPremiumItem.STATIC_PACKET);
        }

        if (player.getVariables().getBoolean("EXPOFF", false)) {
            player.disableExpGain();
            player.tell(ServerText.EXPERIENCE_GAIN_DISABLED);
        }

        player.broadcastUserInfo();

        player.sendPacket(new ValidateLocation(player));

        // Unstuck players that had client open when server crashed.
        player.tell(ActionCancelled.INSTANCE);

        if (ServerConfig.HARDWARE_INFO_ENABLED) {
            WorldPartition.loop()
                    .schedule(
                            () -> {
                                final StringBuilder sb = new StringBuilder();
                                for (int[] i : tracert) {
                                    for (int j : i) {
                                        sb.append(j);
                                        sb.append('.');
                                    }
                                }

                                final String trace = sb.toString();

                                // Whether a hardware info packet was received during this session, before any fallback.
                                final ClientHardwareInfoHolder freshHwInfo =
                                        client.isHardwareReported() ? client.getHardwareInfo() : null;

                                ClientHardwareInfoHolder hwInfo = freshHwInfo;
                                if (hwInfo != null) {
                                    hwInfo.store(player);
                                    TRACE_HWINFO.put(trace, hwInfo);
                                } else {
                                    // The account's own hardware first: that of the route may be a neighbour's.
                                    hwInfo = storedHardware(player);
                                    if (hwInfo != null) {
                                        client.rememberHardware(hwInfo);
                                        TRACE_HWINFO.put(trace, hwInfo);
                                    } else {
                                        hwInfo = TRACE_HWINFO.get(trace);
                                        if (hwInfo != null) {
                                            client.assumeHardwareInfo(hwInfo);
                                        }
                                    }
                                }

                                if (client.isPunishedByHardware(PunishmentType.BAN)) {
                                    Disconnection.of(client).storeAndDeleteWith(LeaveWorld.STATIC_PACKET);
                                    return;
                                }

                                // With RequireFreshHWID a packet must arrive this session; otherwise a stored value
                                // passes.
                                if (ServerConfig.KICK_MISSING_HWID
                                        && (ServerConfig.REQUIRE_FRESH_HWID
                                                ? (freshHwInfo == null)
                                                : (hwInfo == null))) {
                                    Disconnection.of(client).storeAndDeleteWith(LeaveWorld.STATIC_PACKET);
                                } else if (ServerConfig.MAX_PLAYERS_PER_HWID > 0) {
                                    int count = 0;
                                    for (Player plr : World.getPlayers()) {
                                        if (plr.isOnlineInt() == 1) {
                                            final ClientHardwareInfoHolder hwi =
                                                    plr.getClient().getHardwareInfo();
                                            if ((hwi != null) && hwi.equals(hwInfo)) {
                                                count++;
                                            }
                                        }
                                    }

                                    if (count > ServerConfig.MAX_PLAYERS_PER_HWID) {
                                        Disconnection.of(client).storeAndDeleteWith(LeaveWorld.STATIC_PACKET);
                                    }
                                }
                            },
                            ServerConfig.HWID_CHECK_DELAY,
                            TimeUnit.MILLISECONDS);
        }

        if ((player.getRace() == Race.DARK_ELF)) {
            final Skill shadowSense = player.getKnownSkill(CommonSkill.SHADOW_SENSE.getId());
            if (shadowSense != null) {
                boolean isNight = GameTimeTaskManager.getInstance().isNight();
                if (isNight) {
                    player.tell(MessageShown.builder(MessageKey.IT_IS_NOW_MIDNIGHT_AND_THE_EFFECT_OF_S1_CAN_BE_FELT)
                            .skill(shadowSense.getId(), shadowSense.getLevel())
                            .build());
                } else {
                    player.tell(MessageShown.builder(MessageKey.IT_IS_DAWN_AND_THE_EFFECT_OF_S1_WILL_NOW_DISAPPEAR)
                            .skill(shadowSense.getId(), shadowSense.getLevel())
                            .build());
                }
            }
        }

        AntiFeedManager.getInstance().removePlayer(AntiFeedManager.OFFLINE_PLAY, player);

        player.setEnteredWorld();

        if ((player.hasPremiumStatus() || !PremiumSystemConfig.PC_CAFE_ONLY_PREMIUM)
                && PremiumSystemConfig.PC_CAFE_RETAIL_LIKE) {
            PcCafePointsManager.getInstance().run(player);
        }
    }

    static void notifyClanMembers(Player player) {
        final Clan clan = player.getClan();
        // Dismissed while entering: the player is told as soon as they are in the world.
        if ((clan != null) && clan.isMember(player.getObjectId())) {
            clan.getClanMember(player.getObjectId()).setPlayer(player);

            final MessageShownBuilder msg = MessageShown.builder(MessageKey.CLAN_MEMBER_S1_HAS_LOGGED_INTO_GAME);
            msg.text(player.getName());
            clan.broadcastToOtherOnlineMembers(msg.build(), player);
            ClanWindows.tellMemberChanged(player);
        }
    }

    private static void notifySponsorOrApprentice(Player player) {
        if (ClanMemberships.sponsorIdOf(player) != 0) {
            final Player sponsor = World.getPlayer(ClanMemberships.sponsorIdOf(player));
            if (sponsor != null) {
                final MessageShownBuilder msg = MessageShown.builder(MessageKey.YOUR_APPRENTICE_S1_HAS_LOGGED_IN);
                msg.text(player.getName());
                sponsor.tell(msg.build());
            }
        } else if (ClanMemberships.apprenticeIdOf(player) != 0) {
            final Player apprentice = World.getPlayer(ClanMemberships.apprenticeIdOf(player));
            if (apprentice != null) {
                final MessageShownBuilder msg = MessageShown.builder(MessageKey.YOUR_SPONSOR_C1_HAS_LOGGED_IN);
                msg.text(player.getName());
                apprentice.tell(msg.build());
            }
        }
    }

    /** @return {@code null} when the account has none or its text is of an older form */
    private static ClientHardwareInfoHolder storedHardware(Player player) {
        final String stored = player.getAccountVariables().getString(AccountVariables.HWID, null);
        if (stored == null) {
            return null;
        }

        try {
            return new ClientHardwareInfoHolder(stored);
        } catch (RuntimeException e) {
            log.warn(
                    "Could not parse stored hardware info for account {}: {}", player.getAccountName(), e.getMessage());
            return null;
        }
    }
}
