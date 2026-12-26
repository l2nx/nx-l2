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
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.Rates;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.xml.DynamicExpRateData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.NpcPersonalAIData;
import app.l2nx.highfive.death.KillRewards;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.npc.AISkillScope;
import app.l2nx.highfive.entity.actor.enums.npc.AIType;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.holders.npc.FakePlayerHolder;
import app.l2nx.highfive.entity.actor.instance.ClanHallManager;
import app.l2nx.highfive.entity.actor.instance.Doorman;
import app.l2nx.highfive.entity.actor.instance.Fisherman;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.actor.instance.Teleporter;
import app.l2nx.highfive.entity.actor.instance.Trainer;
import app.l2nx.highfive.entity.actor.instance.Warehouse;
import app.l2nx.highfive.entity.actor.stat.NpcStat;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.TownZone;
import app.l2nx.highfive.handler.BypassHandler;
import app.l2nx.highfive.handler.IBypassHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.karma.KarmaSettings;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.TownManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcCanBeSeen;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcEventReceived;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcFirstTalk;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSpawn;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcTeleport;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.mechanics.script.QuestTimer;
import app.l2nx.highfive.mechanics.script.timers.TimerHolder;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.variables.NpcVariables;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.replication.view.NpcShown;
import app.l2nx.highfive.replication.view.NpcStateChanged;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.taskmanagers.CreatureSeeTaskManager;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.view.StoreSignShown;
import app.l2nx.highfive.world.combat.Disposition;
import app.l2nx.highfive.world.combat.Hostility;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.LoggerFactory;

/**
 * This class represents a Non-Player-Creature in the world.<br>
 * It can be a monster or a friendly creature.<br>
 * It uses a template to fetch some static values.
 */
@Slf4j
@SingleWriter
public class Npc extends Creature {
    public static final int INTERACTION_DISTANCE = 250;
    /** Ids of NPCs that see creatures through the OnCreatureSee event. */
    private static final IntOpenHashSet CREATURE_SEE_IDS = new IntOpenHashSet();

    private Spawn spawn;
    private boolean busy = false;
    private String busyMessage;
    private boolean decayed = false;
    private ScheduledFuture<?> despawn;
    private int castleIndex = -2;
    private int fortIndex = -2;

    private boolean inTown = false;
    private Disposition disposition = Disposition.PEACEFUL;
    private long lastSocialBroadcast = 0;
    /** Milliseconds. */
    private static final int MINIMUM_SOCIAL_INTERVAL = 6000;

    private boolean randomAnimationEnabled = true;

    private boolean randomWalkingEnabled = true;

    private boolean walker = false;

    private final boolean talkable = getTemplate().isTalkable();

    private final boolean questMonster = getTemplate().isQuestMonster();

    private final boolean fakePlayer = getTemplate().isFakePlayer();

    private int leftHandItem; // Normally this shouldn't change from the template, but there exist exceptions.

    private int rightHandItem;

    private int enchantEffect;

    private double collisionHeight; // Used for npc grow effect skills.

    private double collisionRadius; // Used for npc grow effect skills.

    private int soulshotamount = 0;
    private int spiritshotamount = 0;

    private int displayEffect = 0;

    private int shotsMask = 0;

    private int killingBlowWeapon;

    private int scriptValue = 0;

    private Int2ObjectOpenHashMap<Npc> summonedNpcs = null;
    private Creature summoner;

    private boolean lethalable = true;
    private boolean coreAIDisabled = false;

    /** {@code null} for one whose script does not ask whom it sees. */
    private ObjectOpenHashSet<Creature> seenCreatures;

    private final List<QuestTimer> questTimers = new ArrayList<>();
    private final List<TimerHolder<?>> timerHolders = new ArrayList<>();

    public Npc(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.Npc);
        vitals().beginHpBar(getMaxHp());

        leftHandItem = getTemplate().getLHandId();
        rightHandItem = getTemplate().getRHandId();
        enchantEffect = GameSettings.NPC.get().randomEnchant()
                ? ClockBridge.random().nextInt(4, 22)
                : getTemplate().getWeaponEnchant();

        collisionHeight = getTemplate().getFCollisionHeight();
        collisionRadius = getTemplate().getFCollisionRadius();
        setFlying(template.isFlying());
        setLethalable(template.isLethalable());
    }

    public Npc(int npcId) {
        this(NpcData.getInstance().getTemplate(npcId));
    }

    /** Whether a lethal blow can fell it. */
    public boolean isLethalable() {
        WorldPartition.assertOwner();
        return lethalable;
    }

    public void setLethalable(boolean lethalable) {
        WorldPartition.assertOwner();
        this.lethalable = lethalable;
    }

    /** @return who has called it, {@code null} for nobody */
    public Creature getSummoner() {
        WorldPartition.assertOwner();
        return summoner;
    }

    public void setSummoner(Creature summoner) {
        WorldPartition.assertOwner();
        this.summoner = summoner;
    }

    /** It neither thinks nor acts of its own accord; its script leads it. */
    public boolean isCoreAIDisabled() {
        WorldPartition.assertOwner();
        return coreAIDisabled;
    }

    public void disableCoreAI(boolean value) {
        WorldPartition.assertOwner();
        coreAIDisabled = value;
    }

    @Override
    public boolean isDisabled() {
        WorldPartition.assertOwner();
        return coreAIDisabled || super.isDisabled();
    }

    public Spawn getSpawn() {
        WorldPartition.assertOwner();
        return spawn;
    }

    public void setSpawn(Spawn spawn) {
        WorldPartition.assertOwner();
        this.spawn = spawn;
    }

    public boolean isBusy() {
        WorldPartition.assertOwner();
        return busy;
    }

    public void setBusy(boolean busy) {
        WorldPartition.assertOwner();
        this.busy = busy;
    }

    public String getBusyMessage() {
        WorldPartition.assertOwner();
        return busyMessage;
    }

    public void setBusyMessage(String busyMessage) {
        WorldPartition.assertOwner();
        this.busyMessage = busyMessage;
    }

    public boolean isDecayed() {
        WorldPartition.assertOwner();
        return decayed;
    }

    public void setDecayed(boolean decayed) {
        WorldPartition.assertOwner();
        this.decayed = decayed;
    }

    public Disposition getDisposition() {
        WorldPartition.assertOwner();
        return disposition;
    }

    public void setDisposition(Disposition disposition) {
        WorldPartition.assertOwner();
        this.disposition = disposition;
    }

    public void setRandomAnimationEnabled(boolean randomAnimationEnabled) {
        WorldPartition.assertOwner();
        this.randomAnimationEnabled = randomAnimationEnabled;
    }

    public boolean isRandomWalkingEnabled() {
        WorldPartition.assertOwner();
        return randomWalkingEnabled;
    }

    @Override
    public boolean isWalker() {
        WorldPartition.assertOwner();
        return walker;
    }

    public boolean isTalkable() {
        WorldPartition.assertOwner();
        return talkable;
    }

    public boolean isQuestMonster() {
        WorldPartition.assertOwner();
        return questMonster;
    }

    @Override
    public boolean isFakePlayer() {
        WorldPartition.assertOwner();
        return fakePlayer;
    }

    public int getLeftHandItem() {
        WorldPartition.assertOwner();
        return leftHandItem;
    }

    public int getRightHandItem() {
        WorldPartition.assertOwner();
        return rightHandItem;
    }

    public int getEnchantEffect() {
        WorldPartition.assertOwner();
        return enchantEffect;
    }

    public double getCollisionHeight() {
        WorldPartition.assertOwner();
        return collisionHeight;
    }

    public void setCollisionHeight(double collisionHeight) {
        WorldPartition.assertOwner();
        this.collisionHeight = collisionHeight;
    }

    public double getCollisionRadius() {
        WorldPartition.assertOwner();
        return collisionRadius;
    }

    public void setCollisionRadius(double collisionRadius) {
        WorldPartition.assertOwner();
        this.collisionRadius = collisionRadius;
    }

    public int getDisplayEffect() {
        WorldPartition.assertOwner();
        return displayEffect;
    }

    public int getKillingBlowWeapon() {
        WorldPartition.assertOwner();
        return killingBlowWeapon;
    }

    public void setKillingBlowWeapon(int killingBlowWeapon) {
        WorldPartition.assertOwner();
        this.killingBlowWeapon = killingBlowWeapon;
    }

    public int getScriptValue() {
        WorldPartition.assertOwner();
        return scriptValue;
    }

    public void setScriptValue(int scriptValue) {
        WorldPartition.assertOwner();
        this.scriptValue = scriptValue;
    }

    public int getSoulShotChance() {
        WorldPartition.assertOwner();
        return getTemplate().getSoulShotChance();
    }

    public int getSpiritShotChance() {
        WorldPartition.assertOwner();
        return getTemplate().getSpiritShotChance();
    }

    public int getMinSkillChance() {
        WorldPartition.assertOwner();
        return getTemplate().getMinSkillChance();
    }

    public int getMaxSkillChance() {
        WorldPartition.assertOwner();
        return getTemplate().getMaxSkillChance();
    }

    public boolean hasSkillChance() {
        WorldPartition.assertOwner();
        final RandomGenerator random = ClockBridge.random();
        final int minChance = getMinSkillChance();
        final int maxChance = getMaxSkillChance();
        return random.nextInt(100) < (minChance < maxChance ? random.nextInt(minChance, maxChance + 1) : minChance);
    }

    public boolean canMove() {
        WorldPartition.assertOwner();
        return getTemplate().canMove();
    }

    public boolean isChaos() {
        WorldPartition.assertOwner();
        return getTemplate().isChaos();
    }

    public List<Skill> getLongRangeSkills() {
        WorldPartition.assertOwner();
        return getTemplate().getAISkills(AISkillScope.LONG_RANGE);
    }

    public List<Skill> getShortRangeSkills() {
        WorldPartition.assertOwner();
        return getTemplate().getAISkills(AISkillScope.SHORT_RANGE);
    }

    public void onRandomAnimation(int animationId) {
        WorldPartition.assertOwner();
        final long now = ClockBridge.gameMillis();
        if ((now - lastSocialBroadcast) > MINIMUM_SOCIAL_INTERVAL) {
            lastSocialBroadcast = now;
            broadcastSocialAction(animationId);
        }
    }

    public boolean hasRandomAnimation() {
        WorldPartition.assertOwner();
        return (GameSettings.NPC.get().idle().longest().isPositive()
                && isRandomAnimationEnabled()
                && (getAiType() != AIType.CORPSE));
    }

    public boolean isRandomAnimationEnabled() {
        WorldPartition.assertOwner();
        return !fakePlayer && randomAnimationEnabled;
    }

    public void setRandomWalking(boolean enabled) {
        WorldPartition.assertOwner();
        randomWalkingEnabled = enabled;
    }

    @Override
    public NpcStat getStat() {
        WorldPartition.assertOwner();
        return (NpcStat) super.getStat();
    }

    @Override
    public void initCharStat() {
        WorldPartition.assertOwner();
        setStat(new NpcStat(this));
    }

    @Override
    public NpcTemplate getTemplate() {
        WorldPartition.assertOwner();
        return (NpcTemplate) super.getTemplate();
    }

    @Override
    public int getId() {
        WorldPartition.assertOwner();
        return getTemplate().getId();
    }

    @Override
    public int getLevel() {
        WorldPartition.assertOwner();
        return getTemplate().getLevel();
    }

    public boolean isAggressive() {
        WorldPartition.assertOwner();
        return false;
    }

    public int getAggroRange() {
        WorldPartition.assertOwner();
        return hasAIValue("aggroRange")
                ? getAIValue("aggroRange")
                : getTemplate().getAggroRange();
    }

    public boolean isInMyClan(Npc npc) {
        WorldPartition.assertOwner();
        return getTemplate().isClan(npc.getTemplate().getClans());
    }

    @Override
    public boolean isUndead() {
        WorldPartition.assertOwner();
        return getTemplate().getRace() == Race.UNDEAD;
    }

    @Override
    public void updateAbnormalEffect() {
        WorldPartition.assertOwner();
        // Its spawn shows it whole.
        if (isSpawned()) {
            Replication.markChanged(this, StateChange.APPEARANCE);
        }
    }

    public boolean isWarehouse() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean canTarget(Player player) {
        WorldPartition.assertOwner();
        if (player.isOutOfControl()) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        if (player.isLockedTarget() && (player.getLockedTarget() != this)) {
            player.getPort().emit(MessageShown.of(MessageKey.OTHER_TARGET_LOCKED));
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        return true;
    }

    public boolean canInteract(Player player) {
        WorldPartition.assertOwner();
        if (player.isCastingNow() || player.isCastingSimultaneouslyNow()) {
            return false;
        } else if (player.isAlikeDead()) {
            return false;
        } else if (Seats.isSitting(player)) {
            return false;
        } else if (PrivateStores.isOpen(player)) {
            return false;
        } else if (!isInsideRadius3D(player, INTERACTION_DISTANCE)) {
            return false;
        } else if (player.getInstanceId() != getInstanceId()) {
            return false;
        }

        return true;
    }

    public Castle getCastle() {
        WorldPartition.assertOwner();
        if (castleIndex < 0) {
            final TownZone town = TownManager.getTown(getX(), getY(), getZ());
            if (town != null) {
                castleIndex = CastleManager.getInstance().getCastleIndex(town.getTaxById());
            }

            if (castleIndex < 0) {
                castleIndex = CastleManager.getInstance().findNearestCastleIndex(this);
            } else {
                inTown = true;
            }
        }

        if (castleIndex < 0) {
            return null;
        }

        return CastleManager.getInstance().getCastles().get(castleIndex);
    }

    public boolean isMyLord(Player player) {
        WorldPartition.assertOwner();
        if (player.isClanLeader()) {
            final int castleId = getCastle() != null ? getCastle().getResidenceId() : -1;
            final int fortId = getFort() != null ? getFort().getResidenceId() : -1;
            return (player.getClan().getCastleId() == castleId)
                    || (player.getClan().getFortId() == fortId);
        }

        return false;
    }

    public SiegableHall getConquerableHall() {
        WorldPartition.assertOwner();
        return CHSiegeManager.getInstance().getNearbyClanHall(getX(), getY(), 10000);
    }

    public Castle getCastle(long maxDistance) {
        WorldPartition.assertOwner();
        final int index = CastleManager.getInstance().findNearestCastleIndex(this, maxDistance);
        if (index < 0) {
            return null;
        }

        return CastleManager.getInstance().getCastles().get(index);
    }

    public Fort getFort() {
        WorldPartition.assertOwner();
        if (fortIndex < 0) {
            final Fort fort = FortManager.getInstance().getFort(getX(), getY(), getZ());
            if (fort != null) {
                fortIndex = FortManager.getInstance().getFortIndex(fort.getResidenceId());
            }

            if (fortIndex < 0) {
                fortIndex = FortManager.getInstance().findNearestFortIndex(this);
            }
        }

        if (fortIndex < 0) {
            return null;
        }

        return FortManager.getInstance().getForts().get(fortIndex);
    }

    public Fort getFort(long maxDistance) {
        WorldPartition.assertOwner();
        final int index = FortManager.getInstance().findNearestFortIndex(this, maxDistance);
        if (index < 0) {
            return null;
        }

        return FortManager.getInstance().getForts().get(index);
    }

    public boolean isInTown() {
        WorldPartition.assertOwner();
        if (castleIndex < 0) {
            getCastle();
        }

        return inTown;
    }

    /** @return {@code false} when it does not react to a link of its page now; it tells the player why, if there is a reason to tell */
    public boolean answers(Player player) {
        WorldPartition.assertOwner();
        if (!canInteract(player)) {
            return false;
        }

        if (busy && (busyMessage != null)) {
            final HtmlDialog html = new HtmlDialog(getObjectId());
            html.setFile(player, "data/html/npcbusy.htm");
            html.replace("%busymessage%", busyMessage);
            html.replace("%npcname%", getName());
            html.replace("%playername%", player.getName());
            player.showHtml(html);
            return false;
        }
        return true;
    }

    /** @param page 0 is the first page */
    public void openTalk(Player player, int page) {
        WorldPartition.assertOwner();
        if ((page == 0) && hasListener(EventType.ON_NPC_FIRST_TALK)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnNpcFirstTalk(this, player), this);
        } else {
            showChatWindow(player, page);
        }
    }

    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        if (!answers(player)) {
            return;
        }

        final IBypassHandler handler = BypassHandler.getInstance().getHandler(command);
        if (handler != null) {
            handler.onCommand(command, player, this);
        } else {
            LoggerFactory.getLogger(getClass()).info("Unknown NPC bypass: \"{}\" NpcId: {}", command, getId());
        }
    }

    @Override
    public Item getActiveWeaponInstance() {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public Weapon getActiveWeaponItem() {
        WorldPartition.assertOwner();
        final int weaponId = getTemplate().getRHandId();
        if (weaponId < 1) {
            return null;
        }

        final ItemTemplate item =
                ItemData.getInstance().getTemplate(getTemplate().getRHandId());
        if (!(item instanceof Weapon)) {
            return null;
        }

        return (Weapon) item;
    }

    @Override
    public Item getSecondaryWeaponInstance() {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public Weapon getSecondaryWeaponItem() {
        WorldPartition.assertOwner();
        final int weaponId = getTemplate().getLHandId();
        if (weaponId < 1) {
            return null;
        }

        final ItemTemplate item =
                ItemData.getInstance().getTemplate(getTemplate().getLHandId());
        if (!(item instanceof Weapon)) {
            return null;
        }

        return (Weapon) item;
    }

    public void insertObjectIdAndShowChatWindow(Player player, String content) {
        WorldPartition.assertOwner();
        player.showHtml(new HtmlDialog(getObjectId(), content.replaceAll("%objectId%", String.valueOf(getObjectId()))));
    }

    /** Resolves {@code data/html/default/<npcId>[-<page>].htm}, else {@code data/html/npcdefault.htm}. */
    public String getHtmlPath(int npcId, int value) {
        WorldPartition.assertOwner();
        String pom = "";
        if (value == 0) {
            pom = Integer.toString(npcId);
        } else {
            pom = npcId + "-" + value;
        }

        final String temp = "data/html/default/" + pom + ".htm";
        if (HtmCache.getInstance().contains(temp)) {
            return temp;
        }

        return "data/html/npcdefault.htm";
    }

    public void showChatWindow(Player player) {
        WorldPartition.assertOwner();
        showChatWindow(player, 0);
    }

    private boolean showPkDenyChatWindow(Player player, String type) {
        final String html = HtmCache.getInstance().getHtm(player, "data/html/" + type + "/" + getId() + "-pk.htm");
        if (html != null) {
            insertObjectIdAndShowChatWindow(player, html);
            player.tell(ActionCancelled.INSTANCE);
            return true;
        }

        return false;
    }

    public void showChatWindow(Player player, int value) {
        WorldPartition.assertOwner();
        if (!talkable) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (CursedHolders.isHolder(player)
                && (!(player.getTarget() instanceof ClanHallManager) || !(player.getTarget() instanceof Doorman))) {
            player.setTarget(player);
            return;
        }

        if (Karma.of(player) > 0) {
            final KarmaSettings settings = GameSettings.KARMA.get();
            if (!settings.shops() && (this instanceof Merchant)) {
                if (showPkDenyChatWindow(player, "merchant")) {
                    return;
                }
            } else if (!settings.usesGatekeepers() && (this instanceof Teleporter)) {
                if (showPkDenyChatWindow(player, "teleporter")) {
                    return;
                }
            } else if (!settings.usesWarehouses() && (this instanceof Warehouse)) {
                if (showPkDenyChatWindow(player, "warehouse")) {
                    return;
                }
            } else if (!settings.shops() && (this instanceof Fisherman)) {
                if (showPkDenyChatWindow(player, "fisherman")) {
                    return;
                }
            }
        }

        if (getTemplate().isType("Auctioneer") && (value == 0)) {
            return;
        }

        final int npcId = getTemplate().getId();

        String filename = SevenSigns.SEVEN_SIGNS_HTML_PATH;
        final int sealAvariceOwner = SevenSigns.getInstance().getSealOwner(SevenSigns.SEAL_AVARICE);
        final int sealGnosisOwner = SevenSigns.getInstance().getSealOwner(SevenSigns.SEAL_GNOSIS);
        final int playerCabal = SevenSigns.getInstance().getPlayerCabal(player.getObjectId());
        final int compWinner = SevenSigns.getInstance().getCabalHighestScore();

        switch (npcId) {
            case 31127: //
            case 31128: //
            case 31129: // Dawn Festival Guides
            case 31130: //
            case 31131: //
            {
                filename += "festival/dawn_guide.htm";
                break;
            }
            case 31137: //
            case 31138: //
            case 31139: // Dusk Festival Guides
            case 31140: //
            case 31141: //
            {
                filename += "festival/dusk_guide.htm";
                break;
            }
            case 31092: // Black Marketeer of Mammon
            {
                filename += "blkmrkt_1.htm";
                break;
            }
            case 31113: // Merchant of Mammon
            {
                if (GameSettings.SEVEN_SIGNS.get().mammonsOnlyForWinners()) {
                    switch (compWinner) {
                        case SevenSigns.CABAL_DAWN: {
                            if ((playerCabal != compWinner) || (playerCabal != sealAvariceOwner)) {
                                player.tell(MessageKey.ONLY_A_LORD_OF_DAWN_MAY_USE_THIS);
                                player.tell(ActionCancelled.INSTANCE);
                                return;
                            }
                            break;
                        }
                        case SevenSigns.CABAL_DUSK: {
                            if ((playerCabal != compWinner) || (playerCabal != sealAvariceOwner)) {
                                player.tell(MessageKey.ONLY_A_REVOLUTIONARY_OF_DUSK_MAY_USE_THIS);
                                player.tell(ActionCancelled.INSTANCE);
                                return;
                            }
                            break;
                        }
                        default: {
                            player.tell(MessageKey.THE_SSQ_COMPETITION_PERIOD_IS_UNDERWAY);
                            return;
                        }
                    }
                }

                filename += "mammmerch_1.htm";
                break;
            }
            case 31126: // Blacksmith of Mammon
            {
                if (GameSettings.SEVEN_SIGNS.get().mammonsOnlyForWinners()) {
                    switch (compWinner) {
                        case SevenSigns.CABAL_DAWN: {
                            if ((playerCabal != compWinner) || (playerCabal != sealGnosisOwner)) {
                                player.tell(MessageKey.ONLY_A_LORD_OF_DAWN_MAY_USE_THIS);
                                player.tell(ActionCancelled.INSTANCE);
                                return;
                            }
                            break;
                        }
                        case SevenSigns.CABAL_DUSK: {
                            if ((playerCabal != compWinner) || (playerCabal != sealGnosisOwner)) {
                                player.tell(MessageKey.ONLY_A_REVOLUTIONARY_OF_DUSK_MAY_USE_THIS);
                                player.tell(ActionCancelled.INSTANCE);
                                return;
                            }
                            break;
                        }
                        default: {
                            player.tell(MessageKey.THE_SSQ_COMPETITION_PERIOD_IS_UNDERWAY);
                            return;
                        }
                    }
                }

                filename += "mammblack_1.htm";
                break;
            }
            case 31132:
            case 31133:
            case 31134:
            case 31135:
            case 31136: // Festival Witches
            case 31142:
            case 31143:
            case 31144:
            case 31145:
            case 31146: {
                filename += "festival/festival_witch.htm";
                break;
            }
            case 31688: {
                if (Ranks.isNoble(player)) {
                    filename = Olympiad.OLYMPIAD_HTML_PATH + "noble_main.htm";
                } else {
                    filename = (getHtmlPath(npcId, value));
                }
                break;
            }
            case 31690:
            case 31769:
            case 31770:
            case 31771:
            case 31772: {
                if (Ranks.isHero(player) || Ranks.isNoble(player)) {
                    filename = Olympiad.OLYMPIAD_HTML_PATH + "hero_main.htm";
                } else {
                    filename = (getHtmlPath(npcId, value));
                }
                break;
            }
            case 36402: {
                if (OlympiadMatches.buffsLeft(player) > 0) {
                    filename = (OlympiadMatches.buffsLeft(player)
                                    == GameSettings.OLYMPIAD.get().match().buffs()
                            ? Olympiad.OLYMPIAD_HTML_PATH + "olympiad_buffs.htm"
                            : Olympiad.OLYMPIAD_HTML_PATH + "olympiad_5buffs.htm");
                } else {
                    filename = Olympiad.OLYMPIAD_HTML_PATH + "olympiad_nobuffs.htm";
                }
                break;
            }
            case 30298: // Blacksmith Pinter
            {
                if (player.isAcademyMember()) {
                    filename = (getHtmlPath(npcId, 1));
                } else {
                    filename = (getHtmlPath(npcId, value));
                }
                break;
            }
            default: {
                if ((npcId >= 31865) && (npcId <= 31918)) {
                    if (value == 0) {
                        filename += "rift/GuardianOfBorder.htm";
                    } else {
                        filename += "rift/GuardianOfBorder-" + value + ".htm";
                    }
                    break;
                }

                if (((npcId >= 31093) && (npcId <= 31094))
                        || ((npcId >= 31172) && (npcId <= 31201))
                        || ((npcId >= 31239) && (npcId <= 31254))) {
                    return;
                }

                filename = (getHtmlPath(npcId, value));
                break;
            }
        }

        final HtmlDialog html = new HtmlDialog(getObjectId());
        html.setFile(player, filename);
        if (this instanceof Merchant) {
            if (GameSettings.PET.get().rentedAt().contains(npcId)) {
                html.replace("_Quest", "_RentPet\">Rent Pet</a><br><a action=\"bypass Script");
            }
        }

        html.replace("%npcname%", String.valueOf(getName()));
        html.replace("%objectId%", String.valueOf(getObjectId()));
        html.replace("%festivalMins%", SevenSignsFestival.getInstance().getTimeToNextFestivalStr());
        player.showHtml(html);

        player.tell(ActionCancelled.INSTANCE);
    }

    public void showChatWindow(Player player, String filename) {
        WorldPartition.assertOwner();
        final HtmlDialog html = new HtmlDialog(getObjectId());
        html.setFile(player, filename);
        html.replace("%objectId%", String.valueOf(getObjectId()));
        player.showHtml(html);

        player.tell(ActionCancelled.INSTANCE);
    }

    /** Modified by RATE_XP, or by DynamicExpRates.xml when enabled. */
    public long getExpReward(int level) {
        WorldPartition.assertOwner();
        if (DynamicExpRateData.getInstance().isEnabled()) {
            return (long)
                    (getTemplate().getExp() * DynamicExpRateData.getInstance().getDynamicExpRate(level));
        }

        return (long) (getTemplate().getExp() * Rates.xp());
    }

    /** Modified by RATE_SP, or by DynamicExpRates.xml when enabled. */
    public int getSpReward(int level) {
        WorldPartition.assertOwner();
        if (DynamicExpRateData.getInstance().isEnabled()) {
            return (int)
                    (getTemplate().getSP() * DynamicExpRateData.getInstance().getDynamicSpRate(level));
        }

        return (int) (getTemplate().getSP() * Rates.sp());
    }

    @Override
    protected boolean die(Creature killer) {
        WorldPartition.assertOwner();
        if (!super.die(killer)) {
            return false;
        }

        // Scripts may swap weapons; reset to the template ones.
        leftHandItem = getTemplate().getLHandId();
        rightHandItem = getTemplate().getRHandId();
        collisionHeight = getTemplate().getFCollisionHeight();
        collisionRadius = getTemplate().getFCollisionRadius();

        final Weapon weapon = (killer != null) ? killer.getActiveWeaponItem() : null;
        killingBlowWeapon = (weapon != null) ? weapon.getId() : 0;
        if (fakePlayer && (killer != null) && killer.isPlayable()) {
            final Player player = killer.controller();
            if (isScriptValue(0) && (Karma.of(this) == 0)) {
                if (FakePlayersConfig.FAKE_PLAYER_KILL_KARMA && Kills.canBeMurder(player, this)) {
                    Karma.addForAMurder(player, false);
                    Kills.setMurders(player, Kills.murders(player) + 1);
                    player.broadcastUserInfo();
                    player.checkItemRestriction();

                    KillRewards.give(player, this, true);

                    if (GameSettings.PVP.get().announcements().enabled() && !player.isGM()) {
                        final String msg = GameSettings.PVP
                                .get()
                                .announcements()
                                .murder()
                                .replace("$killer", player.getName())
                                .replace("$target", getName());
                        if (GameSettings.PVP.get().announcements().asSystemMessage()) {
                            final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_3);
                            sm.text(msg);
                            World.broadcastToAllOnlinePlayers(sm.build());
                        } else {
                            World.broadcastToAllOnlinePlayers(msg, false);
                        }
                    }
                }
            } else if (FakePlayersConfig.FAKE_PLAYER_KILL_PVP) {
                Kills.setWon(player, Kills.won(player) + 1);
                player.broadcastUserInfo();

                KillRewards.give(player, this, false);

                if (GameSettings.PVP.get().announcements().enabled() && !player.isGM()) {
                    final String msg = GameSettings.PVP
                            .get()
                            .announcements()
                            .victory()
                            .replace("$killer", player.getName())
                            .replace("$target", getName());
                    if (GameSettings.PVP.get().announcements().asSystemMessage()) {
                        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_3);
                        sm.text(msg);
                        World.broadcastToAllOnlinePlayers(sm.build());
                    } else {
                        World.broadcastToAllOnlinePlayers(msg, false);
                    }
                }
            }
        }

        DecayTaskManager.getInstance().add(this);
        return true;
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        super.onSpawn();

        soulshotamount = getTemplate().getSoulShot();
        spiritshotamount = getTemplate().getSpiritShot();
        killingBlowWeapon = 0;
        randomAnimationEnabled = getTemplate().isRandomAnimationEnabled();
        randomWalkingEnabled = !WalkingManager.getInstance().isTargeted(this)
                && getTemplate().isRandomWalkEnabled()
                && ((spawn == null) || spawn.isRandomWalking());

        if (isTeleporting()) {
            if (EventDispatcher.getInstance().hasListener(EventType.ON_NPC_TELEPORT, this)) {
                EventDispatcher.getInstance().notifyEventAsync(new OnNpcTeleport(this), this);
            }
        } else if (EventDispatcher.getInstance().hasListener(EventType.ON_NPC_SPAWN, this)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnNpcSpawn(this), this);
        }

        if (!isTeleporting()) {
            WalkingManager.getInstance().onSpawn(this);
        }

        if (CREATURE_SEE_IDS.contains(getId())) {
            watchForCreatures();
        }
    }

    private void watchForCreatures() {
        if (seenCreatures == null) {
            seenCreatures = new ObjectOpenHashSet<>(1);
        }
        CreatureSeeTaskManager.getInstance().add(this);
    }

    private void stopWatchingForCreatures() {
        if (seenCreatures != null) {
            CreatureSeeTaskManager.getInstance().remove(this);
            seenCreatures.clear();
        }
    }

    private int rangeOfSight() {
        final int aggroRange = getTemplate().getAggroRange();
        return aggroRange > 0 ? aggroRange : GameSettings.PARTY.get().range();
    }

    public void updateSeenCreatures() {
        WorldPartition.assertOwner();
        if ((seenCreatures == null) || vitals().isDead() || !isSpawned()) {
            return;
        }

        final WorldRegion region = getWorldRegion();
        if ((region == null) || !region.areNeighborsActive()) {
            return;
        }

        World.forEachVisibleObjectInRange(this, Creature.class, rangeOfSight(), creature -> {
            if (!creature.isInvisible()
                    && seenCreatures.add(creature)
                    && EventDispatcher.getInstance().hasListener(EventType.ON_CREATURE_SEE, this)) {
                EventDispatcher.getInstance()
                        .notifyEventAsync(
                                OnCreatureSee.builder()
                                        .creature(this)
                                        .seen(creature)
                                        .build(),
                                this);
            }
        });
    }

    public void removeSeenCreature(WorldObject worldObject) {
        WorldPartition.assertOwner();
        if (seenCreatures == null) {
            return;
        }

        seenCreatures.remove(worldObject);
    }

    public static void addCreatureSeeId(int id) {
        WorldPartition.assertOwner();
        CREATURE_SEE_IDS.add(id);
    }

    /** Does not remove the object from the World's object map and sends no packets to players. */
    @Override
    public void onDecay() {
        WorldPartition.assertOwner();
        if (decayed) {
            return;
        }

        setDecayed(true);
        // The same object comes back with its spawn, and must not go with the despawn of its former life.
        cancelDespawn();

        super.onDecay();

        if ((spawn != null) && !RaidBossSpawnManager.getInstance().isDefined(getId())) {
            spawn.decreaseCount(this);
        }
        leaveTheInstance();

        WalkingManager.getInstance().onDeath(this);

        final Creature summoner = getSummoner();
        if ((summoner != null) && summoner.isNpc()) {
            summoner.asNpc().removeSummonedNpc(getObjectId());
        }

        stopQuestTimers();
        stopTimerHolders();
        Lives.end(this);

        scriptValue = 0;
    }

    /** An NPC awaiting respawn stays listed: the same object returns, and the end of the run has to stop its spawn. */
    private void leaveTheInstance() {
        if ((getInstanceId() == 0) || ((spawn != null) && spawn.isRespawnScheduled())) {
            return;
        }

        stopWatchingForCreatures();
        final Instance instance = InstanceManager.getInstance().getInstance(getInstanceId());
        if (instance != null) {
            instance.removeNpc(this);
        }
    }

    /** Full removal from the world, known objects and the World's object map; sends no packets to players. */
    @Override
    public boolean deleteMe() {
        WorldPartition.assertOwner();
        try {
            onDecay();
        } catch (Exception e) {
            log.error("Failed decayMe().", e);
        }

        if (isChannelized()) {
            getSkillChannelized().abortChannelization();
        }

        ZoneManager.getInstance().getRegion(this).removeFromZones(this);

        stopWatchingForCreatures();

        return super.deleteMe();
    }

    public void endDecayTask() {
        WorldPartition.assertOwner();
        if (!decayed) {
            DecayTaskManager.getInstance().cancel(this);
            onDecay();
        }
    }

    public void setLHandId(int newWeaponId) {
        WorldPartition.assertOwner();
        leftHandItem = newWeaponId;
        updateAbnormalEffect();
    }

    public void setRHandId(int newWeaponId) {
        WorldPartition.assertOwner();
        rightHandItem = newWeaponId;
        updateAbnormalEffect();
    }

    public void setEnchant(int newEnchantValue) {
        WorldPartition.assertOwner();
        enchantEffect = newEnchantValue;
        updateAbnormalEffect();
    }

    public boolean isShowName() {
        WorldPartition.assertOwner();
        return getTemplate().isShowName();
    }

    @Override
    public boolean isTargetable() {
        WorldPartition.assertOwner();
        return getTemplate().isTargetable();
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        if (isVisibleFor(player)) {
            if (fakePlayer) {
                showTo(List.of(player));
            } else {
                player.tell(NpcShown.of(this, Hostility.attacksOnClick(player, this)));
            }
        }
    }

    @Override
    public void showTo(Collection<Player> viewers) {
        WorldPartition.assertOwner();
        if (!fakePlayer) {
            Replication.tellByClick(this, viewers, attackable -> NpcShown.of(this, attackable));
            return;
        }

        Replication.tell(viewers, PlayerShown.of(this));

        final FakePlayerHolder fakePlayerInfo = getTemplate().getFakePlayerInfo();
        final int storeType = fakePlayerInfo.getPrivateStoreType();
        if (storeType > 0) {
            final String message = fakePlayerInfo.getPrivateStoreMessage();
            if (!message.isEmpty()) {
                final PrivateStoreType kind = PrivateStoreType.findById(storeType);
                switch (kind) {
                    case SELL, PACKAGE_SELL, BUY, MANUFACTURE ->
                        Replication.tell(viewers, new StoreSignShown(getObjectId(), kind, message));
                    case null, default -> {}
                }
            }
        }
    }

    /** The viewers are up to two groups, those whose click attacks it and the others, each with a frame of its own. */
    @Override
    public void broadcastInfo() {
        WorldPartition.assertOwner();
        if (fakePlayer) {
            Audience.emit(PlayerShown.of(this), this::forEachViewerPort);
            return;
        }
        final List<Player> attackers = new ArrayList<>();
        final List<Player> others = new ArrayList<>();
        forEachViewer(viewer -> (Hostility.attacksOnClick(viewer, this) ? attackers : others).add(viewer));
        // Most NPCs change where nobody looks: nothing is calculated for them.
        if (attackers.isEmpty() && others.isEmpty()) {
            return;
        }
        if (attackers.isEmpty() || others.isEmpty()) {
            // One hand-over per event loop, not per viewer.
            Audience.emit(NpcShown.of(this, others.isEmpty()), this::forEachViewerPort);
        } else {
            Replication.tell(attackers, NpcShown.of(this, true));
            Replication.tell(others, NpcShown.of(this, false));
        }
    }

    public void showNoTeachHtml(Player player) {
        WorldPartition.assertOwner();
        final int npcId = getId();
        String html = "";
        if (this instanceof Warehouse) {
            html = HtmCache.getInstance().getHtm(player, "data/html/warehouse/" + npcId + "-noteach.htm");
        } else if (this instanceof Trainer) {
            html = HtmCache.getInstance().getHtm(player, "data/html/trainer/" + npcId + "-noteach.htm");

            if (html == null) {
                html = HtmCache.getInstance()
                        .getHtm(player, "data/scripts/ai/others/HealerTrainer/" + npcId + "-noteach.html");
            }
        }

        final HtmlDialog noTeachMsg = new HtmlDialog(getObjectId());
        if (html == null) {
            log.warn("Npc {} missing noTeach html!", npcId);
            noTeachMsg.setHtml("<html><body>I cannot teach you any skills.<br>You must find your current class"
                    + " teachers.</body></html>");
        } else {
            noTeachMsg.setHtml(html);
            noTeachMsg.replace("%objectId%", String.valueOf(getObjectId()));
        }

        player.showHtml(noTeachMsg);
    }

    /** Of several despawns the earliest counts. One of an NPC that is gone before is forgotten. */
    public Npc scheduleDespawn(long delay) {
        WorldPartition.assertOwner();
        if (decayed || ((despawn != null) && (despawn.getDelay(TimeUnit.MILLISECONDS) <= delay))) {
            return this;
        }

        cancelDespawn();
        despawn = WorldPartition.loop().schedule(this::deleteMe, delay, TimeUnit.MILLISECONDS);
        return this;
    }

    private void cancelDespawn() {
        if (despawn != null) {
            despawn.cancel(false);
            despawn = null;
        }
    }

    @Override
    public void tellScriptsOfTheSkill(Skill skill, WorldObject target) {
        WorldPartition.assertOwner();
        if ((target != null)
                && target.isPlayable()
                && EventDispatcher.getInstance().hasListener(EventType.ON_NPC_SKILL_FINISHED, this)) {
            EventDispatcher.getInstance()
                    .notifyEventAsync(
                            OnNpcSkillFinished.builder()
                                    .caster(this)
                                    .target(target.controller())
                                    .skill(skill)
                                    .build(),
                            this);
        }
    }

    @Override
    public boolean isMovementDisabled() {
        WorldPartition.assertOwner();
        return super.isMovementDisabled() || !canMove() || (getAiType() == AIType.CORPSE);
    }

    public AIType getAiType() {
        WorldPartition.assertOwner();
        return getTemplate().getAIType();
    }

    public void setDisplayEffect(int value) {
        WorldPartition.assertOwner();
        if (value != displayEffect) {
            displayEffect = value;
            Replication.emit(this, new NpcStateChanged(getObjectId(), value));
        }
    }

    public int getColorEffect() {
        WorldPartition.assertOwner();
        return 0;
    }

    @Override
    public boolean isNpc() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public Npc asNpc() {
        WorldPartition.assertOwner();
        return this;
    }

    public void setWalker(boolean value) {
        WorldPartition.assertOwner();
        walker = value;
    }

    @Override
    public boolean isChargedShot(ShotType type) {
        WorldPartition.assertOwner();
        return (shotsMask & type.getMask()) == type.getMask();
    }

    @Override
    public void setChargedShot(ShotType type, boolean charged) {
        WorldPartition.assertOwner();
        if (charged) {
            shotsMask |= type.getMask();
        } else {
            shotsMask &= ~type.getMask();
        }
    }

    @Override
    public void rechargeShots(boolean physical, boolean magic) {
        WorldPartition.assertOwner();
        if (fakePlayer && FakePlayersConfig.FAKE_PLAYER_USE_SHOTS) {
            if (physical) {
                Replication.emit(this, SkillAnimationPlayed.of(this, 2154, 1));
                setChargedShot(ShotType.SOULSHOTS, true);
            }

            if (magic) {
                Replication.emit(this, SkillAnimationPlayed.of(this, 2159, 1));
                setChargedShot(ShotType.SPIRITSHOTS, true);
            }
        } else if ((soulshotamount > 0) || (spiritshotamount > 0)) {
            if (physical) {
                if ((soulshotamount == 0) || (ClockBridge.random().nextInt(100) > getSoulShotChance())) {
                    return;
                }

                soulshotamount--;
                Replication.emit(this, SkillAnimationPlayed.of(this, 2154, 1));
                setChargedShot(ShotType.SOULSHOTS, true);
            }

            if (magic) {
                if ((spiritshotamount == 0) || (ClockBridge.random().nextInt(100) > getSpiritShotChance())) {
                    return;
                }

                spiritshotamount--;
                Replication.emit(this, SkillAnimationPlayed.of(this, 2159, 1));
                setChargedShot(ShotType.SPIRITSHOTS, true);
            }
        }
    }

    public boolean isScriptValue(int value) {
        WorldPartition.assertOwner();
        return scriptValue == value;
    }

    public int getAIValue(String paramName) {
        WorldPartition.assertOwner();
        return hasAIValue(paramName)
                ? NpcPersonalAIData.getInstance().getAIValue(getSpawn().getName(), paramName)
                : -1;
    }

    public boolean hasAIValue(String paramName) {
        WorldPartition.assertOwner();
        return (getSpawn() != null)
                && (getSpawn().getName() != null)
                && NpcPersonalAIData.getInstance().hasAIValue(getSpawn().getName(), paramName);
    }

    public boolean isInMySpawnGroup(Npc npc) {
        WorldPartition.assertOwner();
        return ((getSpawn() != null)
                && (npc.getSpawn() != null)
                && (getSpawn().getName() != null)
                && (getSpawn().getName().equals(npc.getSpawn().getName())));
    }

    public boolean staysInSpawnLoc() {
        WorldPartition.assertOwner();
        return ((spawn != null) && (spawn.getX() == getX()) && (spawn.getY() == getY()));
    }

    public boolean hasVariables() {
        WorldPartition.assertOwner();
        return getScript(NpcVariables.class) != null;
    }

    public NpcVariables getVariables() {
        WorldPartition.assertOwner();
        final NpcVariables vars = getScript(NpcVariables.class);
        return vars != null ? vars : addScript(new NpcVariables());
    }

    public void broadcastEvent(String eventName, int radius, WorldObject reference) {
        WorldPartition.assertOwner();
        World.forEachVisibleObjectInRange(this, Npc.class, radius, obj -> {
            if (obj.hasListener(EventType.ON_NPC_EVENT_RECEIVED)) {
                EventDispatcher.getInstance()
                        .notifyEventAsync(
                                OnNpcEventReceived.builder()
                                        .eventName(eventName)
                                        .sender(this)
                                        .receiver(obj)
                                        .reference(reference)
                                        .build(),
                                obj);
            }
        });
    }

    public void sendScriptEvent(String eventName, WorldObject receiver, WorldObject reference) {
        WorldPartition.assertOwner();
        if (EventDispatcher.getInstance().hasListener(EventType.ON_NPC_EVENT_RECEIVED, receiver)) {
            EventDispatcher.getInstance()
                    .notifyEventAsync(
                            OnNpcEventReceived.builder()
                                    .eventName(eventName)
                                    .sender(this)
                                    .receiver(receiver.asNpc())
                                    .reference(reference)
                                    .build(),
                            receiver);
        }
    }

    public Location getPointInRange(int radiusMin, int radiusMax) {
        WorldPartition.assertOwner();
        if ((radiusMax == 0) || (radiusMax < radiusMin)) {
            return new Location(getX(), getY(), getZ());
        }

        final RandomGenerator random = ClockBridge.random();
        final int radius = random.nextInt(radiusMin, radiusMax + 1);
        final double angle = random.nextDouble() * 2 * Math.PI;
        return new Location(
                (int) (getX() + (radius * Math.cos(angle))), (int) (getY() + (radius * Math.sin(angle))), getZ());
    }

    public GroundItem dropItem(Creature creature, int itemId, long itemCount) {
        WorldPartition.assertOwner();
        return GroundItems.drop(this, creature, itemId, itemCount);
    }

    public GroundItem dropItem(Creature creature, ItemHolder item) {
        WorldPartition.assertOwner();
        return dropItem(creature, item.getId(), item.getCount());
    }

    @Override
    public String getName() {
        WorldPartition.assertOwner();
        return getTemplate().getName();
    }

    @Override
    public boolean isVisibleFor(Player player) {
        WorldPartition.assertOwner();
        if (hasListener(EventType.ON_NPC_CAN_BE_SEEN)) {
            final TerminateReturn term = EventDispatcher.getInstance()
                    .notifyEvent(new OnNpcCanBeSeen(this, player), this, TerminateReturn.class);
            if (term != null) {
                return term.terminate();
            }
        }

        return super.isVisibleFor(player);
    }

    public void addSummonedNpc(Npc npc) {
        WorldPartition.assertOwner();
        if (summonedNpcs == null) {
            summonedNpcs = new Int2ObjectOpenHashMap<>();
        }

        summonedNpcs.put(npc.getObjectId(), npc);

        npc.setSummoner(this);
    }

    public void removeSummonedNpc(int objectId) {
        WorldPartition.assertOwner();
        if (summonedNpcs != null) {
            summonedNpcs.remove(objectId);
        }
    }

    public int getSummonedNpcCount() {
        WorldPartition.assertOwner();
        return summonedNpcs != null ? summonedNpcs.size() : 0;
    }

    public void resetSummonedNpcs() {
        WorldPartition.assertOwner();
        if (summonedNpcs != null) {
            summonedNpcs.clear();
        }
    }

    public void say(ChatType type, String text) {
        WorldPartition.assertOwner();
        say(type, new NpcLine.Text(text));
    }

    public void say(ChatType type, NpcStringId string, String... parameters) {
        WorldPartition.assertOwner();
        say(type, NpcLine.localized(string, parameters));
    }

    private void say(ChatType type, NpcLine line) {
        final NpcSpoke speech = speech(type, line);
        Audience.emit(speech, this::forEachViewerPort);
    }

    public void sayInRange(int range, ChatType type, NpcLine line) {
        WorldPartition.assertOwner();
        final NpcSpoke speech = speech(type, line);
        Audience.emit(
                speech,
                send -> forEachViewer(player -> {
                    if (isInsideRadius3D(player, range)) {
                        send.accept(player.getPort());
                    }
                }));
    }

    public void sayTo(Player player, ChatType type, NpcStringId string, String... parameters) {
        WorldPartition.assertOwner();
        sayTo(player, type, NpcLine.localized(string, parameters));
    }

    public void sayTo(Player player, ChatType type, NpcLine line) {
        WorldPartition.assertOwner();
        player.getPort().emit(speech(type, line));
    }

    private NpcSpoke speech(ChatType type, NpcLine line) {
        return NpcSpoke.builder()
                .npcHandle(getObjectId())
                .npcDisplayId(getTemplate().getDisplayId())
                .type(type)
                .line(line)
                .build();
    }

    @Override
    public int getMinShopDistance() {
        WorldPartition.assertOwner();
        return GameSettings.PRIVATE_STORE_DISTANCE.get().fromNpc();
    }

    public void addQuestTimer(QuestTimer questTimer) {
        WorldPartition.assertOwner();
        questTimers.add(questTimer);
    }

    public void removeQuestTimer(QuestTimer questTimer) {
        WorldPartition.assertOwner();
        questTimers.remove(questTimer);
    }

    public void stopQuestTimers() {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<QuestTimer> timers = ScratchBuffers.snapshot(questTimers)) {
            for (QuestTimer timer : timers) {
                timer.cancelTask();
            }
        }

        questTimers.clear();
    }

    public void addTimerHolder(TimerHolder<?> timer) {
        WorldPartition.assertOwner();
        timerHolders.add(timer);
    }

    public void removeTimerHolder(TimerHolder<?> timer) {
        WorldPartition.assertOwner();
        timerHolders.remove(timer);
    }

    public void stopTimerHolders() {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<TimerHolder<?>> timers = ScratchBuffers.snapshot(timerHolders)) {
            for (TimerHolder<?> timer : timers) {
                timer.cancelTimer();
            }
        }

        timerHolders.clear();
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append(':');
        sb.append(((NpcTemplate) uncheckedTemplate()).getName());
        sb.append('(');
        sb.append(((NpcTemplate) uncheckedTemplate()).getId());
        sb.append(")[");
        sb.append(uncheckedObjectId());
        sb.append(']');
        return sb.toString();
    }
}
