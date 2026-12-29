package lol.wilkyy.matoCore.combat;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.AttackRange;
import io.papermc.paper.datacomponent.item.BlocksAttacks;
import io.papermc.paper.datacomponent.item.blocksattacks.DamageReduction;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

/**
 * 1.8-style combat on every server. The numbers are in old-combat.yml inside the jar, so they can't differ between
 * the servers. The other plugins only decide who may fight, by cancelling the damage, and pass their weapons
 * through {@link #adjust} or {@link #reach}. Every part has its own switch:
 * <ul>
 *   <li>no attack cooldown (attack speed so high the cooldown is always full: spam clicking works)</li>
 *   <li>no sweep attacks</li>
 *   <li>1.8 hits on players: sprint crits, no attack sounds, 1.8 immunity after a hit and hitbox size</li>
 *   <li>1.8 sword damage, or the game's own</li>
 *   <li>sword blocking: hold right click to take (damage + 1) / 2, like 1.8 (vanilla blocks_attacks component)</li>
 *   <li>1.8 knockback: also in the air, sprint hits push further and a little up</li>
 *   <li>1.8 armour: every armour point blocks 4 % of the damage, toughness does nothing</li>
 *   <li>1.8 regeneration: 1 health every 4 seconds while fed, no fast saturation healing</li>
 *   <li>a fishing hook that hits pushes the player away</li>
 *   <li>no offhand</li>
 * </ul>
 * Everything works with an unmodified client.
 */
public final class OldCombat implements Listener {

    private static final NamespacedKey BASE_ATTACK_DAMAGE = NamespacedKey.minecraft("base_attack_damage");
    private static final NamespacedKey BASE_ATTACK_SPEED = NamespacedKey.minecraft("base_attack_speed");
    private static final double DEFAULT_ATTACK_SPEED = 4.0;

    /** Null while MatoCore is not running. */
    private static OldCombat instance;

    private final JavaPlugin plugin;
    private final Map<UUID, Integer> knockbackTick = new HashMap<>();
    /** The last hit each player took, before blocking and armour. */
    private final Map<UUID, Double> lastDamage = new HashMap<>();
    private final Map<UUID, Fall> fallSpeed = new HashMap<>();
    /** The hit being handled now: its damage before any reduction, and whether it got through. */
    private double rawDamage;
    private boolean landed;

    private record Fall(double speed, int tick) {
    }

    private boolean enabled = true;
    private double attackSpeed;
    private boolean noCooldown;
    private boolean noSweep;
    private boolean swordDamage;
    private final Map<Material, Double> damages = new HashMap<>();
    private boolean blocking;
    private boolean attacks;
    private float hitboxMargin;
    private boolean knockback;
    private boolean hookKnockback;
    private double kbHorizontal;
    private double kbVertical;
    private double kbVerticalLimit;
    private double kbExtraHorizontal;
    private double kbExtraVertical;
    private boolean armour;
    private boolean regen;
    private int regenTicks;
    private boolean noOffhand;

    public OldCombat(JavaPlugin plugin) {
        this.plugin = plugin;
        load();
        instance = this;
        selfCheck();
        Bukkit.getOnlinePlayers().forEach(this::apply);
        Bukkit.getScheduler().runTaskTimer(plugin, this::regenTick, regenTicks, regenTicks);
    }

    private void load() {
        ConfigurationSection c = YamlConfiguration.loadConfiguration(new InputStreamReader(
                Objects.requireNonNull(plugin.getResource("old-combat.yml")), StandardCharsets.UTF_8));
        ConfigurationSection games = c.getConfigurationSection("games");
        for (String game : games == null ? List.<String>of() : games.getKeys(false)) {
            ConfigurationSection own = games.getConfigurationSection(game);
            if (own != null && Bukkit.getPluginManager().getPlugin(game) != null) { // MatoCore starts before the games
                own.getValues(true).forEach((key, value) -> {
                    if (!(value instanceof ConfigurationSection)) {
                        c.set(key, value);
                    }
                });
            }
        }
        noCooldown = c.getBoolean("no-attack-cooldown", true);
        attackSpeed = c.getDouble("attack-speed", 1024);
        noSweep = c.getBoolean("no-sweep", true);
        swordDamage = c.getBoolean("sword-damage.enabled", true);
        damages.clear();
        ConfigurationSection d = c.getConfigurationSection("sword-damage");
        if (d != null) {
            for (String key : d.getKeys(false)) {
                Material material = Material.matchMaterial(key.toUpperCase(Locale.ROOT));
                if (material != null) {
                    damages.put(material, d.getDouble(key));
                } else if (!key.equals("enabled")) {
                    plugin.getLogger().warning("old-combat.yml: no item called '" + key + "'");
                }
            }
        }
        blocking = c.getBoolean("sword-blocking", true);
        attacks = c.getBoolean("old-attacks", true);
        hitboxMargin = (float) Math.clamp(c.getDouble("hitbox-margin", 0.1), 0, 1);
        knockback = c.getBoolean("knockback.enabled", true);
        hookKnockback = c.getBoolean("knockback.fishing-hook", true);
        kbHorizontal = c.getDouble("knockback.horizontal", 0.4);
        kbVertical = c.getDouble("knockback.vertical", 0.4);
        kbVerticalLimit = c.getDouble("knockback.vertical-limit", 0.4);
        kbExtraHorizontal = c.getDouble("knockback.extra-horizontal", 0.5);
        kbExtraVertical = c.getDouble("knockback.extra-vertical", 0.1);
        armour = c.getBoolean("old-armour", true);
        regen = c.getBoolean("old-regen.enabled", true);
        regenTicks = Math.max(1, c.getInt("old-regen.interval-ticks", 80));
        noOffhand = c.getBoolean("no-offhand", true);
    }

    /** Builds one 1.8 sword at the start, so a broken item setting shows in the log instead of mid-game. */
    private void selfCheck() {
        try {
            adjust(new ItemStack(Material.DIAMOND_SWORD));
        } catch (RuntimeException e) {
            swordDamage = false;
            blocking = false;
            attacks = false;
            plugin.getLogger().log(Level.WARNING, "1.8 combat: swords can't be changed, so they stay as they are in the game", e);
        }
    }

    /**
     * Turns 1.8 combat on or off on this server until it restarts. Swords made before that keep how they were:
     * whoever gave them has to give them again.
     */
    public static void setEnabled(boolean on) {
        if (instance != null) {
            instance.enabled = on;
            Bukkit.getOnlinePlayers().forEach(instance::apply);
        }
    }

    public static boolean isEnabled() {
        return instance != null && instance.enabled;
    }

    /** When the server stops: the game saves the attack speed with the player. */
    public void stop() {
        instance = null;
        Bukkit.getOnlinePlayers().forEach(player -> attackSpeed(player, DEFAULT_ATTACK_SPEED));
    }

    /** Very high with 1.8 combat, the game's own otherwise. */
    private void apply(Player player) {
        attackSpeed(player, enabled && noCooldown ? attackSpeed : DEFAULT_ATTACK_SPEED);
    }

    private static void attackSpeed(Player player, double value) {
        AttributeInstance speed = player.getAttribute(Attribute.ATTACK_SPEED);
        if (speed != null) {
            speed.setBaseValue(value);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        apply(event.getPlayer());
    }

    /** Gives a sword its 1.8 damage, reach and blocking; other items are returned as they are. */
    public static ItemStack adjust(ItemStack item) {
        OldCombat oc = instance;
        if (item == null || oc == null || !oc.enabled || !item.getType().name().endsWith("_SWORD")) {
            return item;
        }
        Double damage = oc.damages.get(item.getType());
        if (oc.swordDamage && damage != null) {
            // Same key as vanilla's own modifier, so the tooltip shows the total like a normal sword.
            // Setting modifiers replaces the sword's defaults, so vanilla's sword attack speed goes back on too.
            item.editMeta(meta -> {
                meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(
                        BASE_ATTACK_DAMAGE, damage - 1, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
                meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                        BASE_ATTACK_SPEED, -2.4, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
            });
        }
        reach(item);
        if (oc.blocking) {
            // 1.8 blocking: you take (damage + 1) / 2, so the blocked part is 0.5 * damage - 0.5. From any direction.
            item.setData(DataComponentTypes.BLOCKS_ATTACKS, BlocksAttacks.blocksAttacks()
                    .blockDelaySeconds(0)
                    .disableCooldownScale(0)
                    .addDamageReduction(DamageReduction.damageReduction()
                            .horizontalBlockingAngle(180).base(-0.5f).factor(0.5f).build())
                    .blockSound(null)
                    .disableSound(null)
                    .build());
        }
        return item;
    }

    /** Gives any weapon the 1.8 reach: 3 blocks to a hitbox that is a little bigger on every side. */
    public static ItemStack reach(ItemStack item) {
        if (isEnabled() && instance.attacks) {
            item.setData(DataComponentTypes.ATTACK_RANGE, AttackRange.attackRange()
                    .minReach(0).maxReach(3).minCreativeReach(0).maxCreativeReach(5)
                    .hitboxMargin(instance.hitboxMargin).mobFactor(1).build());
        }
        return item;
    }

    // ------------------------------------------------------------------ listeners

    /** Sweep attacks do not exist in 1.8. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSweep(EntityDamageEvent event) {
        if (enabled && noSweep && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
            event.setCancelled(true);
        }
    }

    /**
     * A player hitting a player, start to finish as in 1.8. The game's own attack is replaced, because
     * it can't crit while sprinting and adds sweeps and attack sounds.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        if (!enabled || !attacks || !event.willAttack() || !(event.getAttacked() instanceof Player victim)) {
            return;
        }
        event.setCancelled(true);
        Player attacker = event.getPlayer();
        AttributeInstance strength = attacker.getAttribute(Attribute.ATTACK_DAMAGE);
        double damage = strength == null ? 1 : strength.getValue();
        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        int sharpness = weapon.getEnchantmentLevel(Enchantment.SHARPNESS);
        boolean crit = attacker.getFallDistance() > 0 && !attacker.isOnGround() && !attacker.isClimbing()
                && !attacker.isInWater() && !attacker.isInsideVehicle()
                && !attacker.hasPotionEffect(PotionEffectType.BLINDNESS);
        if (crit) {
            damage *= 1.5;
        }
        damage += sharpness * 1.25; // a crit doesn't multiply the enchantment
        if (damage <= 0) {
            return;
        }

        boolean pushes = attacker.isSprinting() || weapon.getEnchantmentLevel(Enchantment.KNOCKBACK) > 0;
        landed = false;
        victim.damage(damage, DamageSource.builder(DamageType.PLAYER_ATTACK)
                .withCausingEntity(attacker).withDirectEntity(attacker).build());
        if (!landed) {
            return;
        }
        if (pushes) {
            attacker.setSprinting(false); // so the next sprint hit needs a new sprint (w-tap)
        }
        Location middle = victim.getLocation().add(0, victim.getHeight() / 2, 0);
        if (crit) {
            victim.getWorld().spawnParticle(Particle.CRIT, middle, 16, 0.3, 0.5, 0.3, 0.3);
        }
        if (sharpness > 0) {
            victim.getWorld().spawnParticle(Particle.ENCHANTED_HIT, middle, 16, 0.3, 0.5, 0.3, 0.3);
        }
        int fire = weapon.getEnchantmentLevel(Enchantment.FIRE_ASPECT);
        if (fire > 0) {
            victim.setFireTicks(Math.max(victim.getFireTicks(), fire * 80));
        }
        if (weapon.getType().getMaxDurability() > 0) {
            attacker.damageItemStack(EquipmentSlot.HAND, 1);
        }
    }

    /**
     * 1.8 damage. For half a second after a hit only a stronger one counts, and only by the difference.
     * The game compares with what was left after blocking, so every click on a blocking player would
     * count; this compares the hits themselves. Then blocking, then armour: 4 % for every point.
     * Runs before the game's lethal-damage check.
     */
    @SuppressWarnings("deprecation") // the damage modifier API is the only way to change armour reduction
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!enabled || !(event.getEntity() instanceof Player player)) {
            return;
        }
        double raw = event.getDamage(DamageModifier.BASE);
        rawDamage = raw;
        double blocked = modifier(event, DamageModifier.BLOCKING);
        double before = raw + modifier(event, DamageModifier.INVULNERABILITY_REDUCTION) + blocked;
        double damage = raw;
        if (attacks && isImmune(player)) {
            double last = lastDamage.getOrDefault(player.getUniqueId(), 0.0);
            if (raw <= last) {
                event.setCancelled(true);
                return;
            }
            damage = raw - last;
            event.setDamage(DamageModifier.BASE, damage);
            set(event, DamageModifier.INVULNERABILITY_REDUCTION, 0);
            if (blocked < 0) {
                blocked = blocking ? -Math.max(0, damage * 0.5 - 0.5) : blocked * damage / raw;
                set(event, DamageModifier.BLOCKING, blocked);
            }
        }
        damage = Math.max(0, damage + blocked);

        // The later parts were worked out from the game's own numbers: keep their share of the damage.
        double armourPart = modifier(event, DamageModifier.ARMOR);
        double resistancePart = modifier(event, DamageModifier.RESISTANCE);
        double magicPart = modifier(event, DamageModifier.MAGIC);
        double armourShare = share(armourPart, before);
        double resistanceShare = share(resistancePart, before + armourPart);
        double magicShare = share(magicPart, before + armourPart + resistancePart);
        if (armour && armourPart < 0) { // 0: this damage ignores armour
            AttributeInstance armourPoints = player.getAttribute(Attribute.ARMOR);
            double points = armourPoints == null ? 0 : Math.min(20, Math.max(0, armourPoints.getValue()));
            armourShare = -points * 0.04;
        }
        damage += set(event, DamageModifier.ARMOR, damage * armourShare);
        damage += set(event, DamageModifier.RESISTANCE, damage * resistanceShare);
        damage += set(event, DamageModifier.MAGIC, damage * magicShare);
        set(event, DamageModifier.ABSORPTION, -Math.min(player.getAbsorptionAmount(), Math.max(0, damage)));
    }

    /** Remembers the hit for the immunity check above. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent event) {
        if (enabled && event.getEntity() instanceof Player player) {
            lastDamage.put(player.getUniqueId(), rawDamage);
            landed = true;
        }
    }

    /** The first half of the time after a hit, when only a stronger hit counts. */
    private static boolean isImmune(Player player) {
        return player.getNoDamageTicks() > player.getMaximumNoDamageTicks() / 2;
    }

    @SuppressWarnings("deprecation")
    private static double modifier(EntityDamageEvent event, DamageModifier modifier) {
        return event.isApplicable(modifier) ? event.getDamage(modifier) : 0;
    }

    @SuppressWarnings("deprecation")
    private static double set(EntityDamageEvent event, DamageModifier modifier, double value) {
        if (!event.isApplicable(modifier)) {
            return 0;
        }
        event.setDamage(modifier, value);
        return value;
    }

    private static double share(double part, double of) {
        return of > 0 ? part / of : 0;
    }

    /** How fast each player really moves up or down; the server's own velocity for a player says nothing. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (enabled && knockback && event.hasChangedPosition()) {
            fallSpeed.put(event.getPlayer().getUniqueId(),
                    new Fall(event.getTo().getY() - event.getFrom().getY(), Bukkit.getCurrentTick()));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        fallSpeed.remove(id);
        lastDamage.remove(id);
        knockbackTick.remove(id);
        attackSpeed(event.getPlayer(), DEFAULT_ATTACK_SPEED); // the game saves it with the player
    }

    /** Vertical speed as a 1.8 server had it: gravity's small pull on the ground, the real speed in the air. */
    private double verticalSpeed(Player player) {
        Fall fall = fallSpeed.get(player.getUniqueId());
        if (player.isOnGround() || fall == null || Bukkit.getCurrentTick() - fall.tick() > 2) {
            return -0.0784;
        }
        return (fall.speed() - 0.08) * 0.98;
    }

    /**
     * The hurt animation for a hit that a sword block only softened. The game treats every blocked hit
     * like a shield's: no red flash, no camera tilt, and no hurt sound for the victim (others hear it).
     */
    @SuppressWarnings("deprecation") // the damage modifier API is the only way to see what was blocked
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockedHit(EntityDamageEvent event) {
        if (!enabled || !blocking || !(event.getEntity() instanceof Player victim)
                || !event.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING)
                || event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) >= 0
                || event.getFinalDamage() <= 0) {
            return;
        }
        // Still flashing from the last hit: the game shows no new animation then either.
        if (isImmune(victim)) {
            return;
        }
        float yaw = 0; // the camera tilts away from the hit; 0 is straight ahead
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            Location from = byEntity.getDamager().getLocation();
            Location at = victim.getLocation();
            yaw = (float) Math.toDegrees(Math.atan2(from.getZ() - at.getZ(), from.getX() - at.getX())) - 90 - at.getYaw();
        }
        victim.playHurtAnimation(yaw);
        victim.playSound(victim, Sound.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1f,
                1f + (float) (Math.random() - Math.random()) * 0.2f);
    }

    /** 1.8 knockback, applied by us for player-on-player melee hits that really did damage. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!enabled || !knockback || event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || !(event.getEntity() instanceof Player victim) || !(event.getDamager() instanceof Player attacker)) {
            return;
        }
        double dx = attacker.getLocation().getX() - victim.getLocation().getX();
        double dz = attacker.getLocation().getZ() - victim.getLocation().getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4) {
            dx = Math.random() - 0.5;
            dz = Math.random() - 0.5;
            length = Math.sqrt(dx * dx + dz * dz);
        }
        // A stronger hit during the immunity adds damage, but doesn't push again. Only a sprint does.
        boolean first = !isImmune(victim);
        double x = first ? -dx / length * kbHorizontal : 0;
        double y = first ? Math.min(kbVerticalLimit, verticalSpeed(victim) / 2 + kbVertical) : 0;
        double z = first ? -dz / length * kbHorizontal : 0;

        int bonus = attacker.isSprinting() ? 1 : 0;
        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        bonus += weapon.getEnchantmentLevel(Enchantment.KNOCKBACK);
        if (bonus > 0) {
            double yaw = Math.toRadians(attacker.getLocation().getYaw());
            x += -Math.sin(yaw) * bonus * kbExtraHorizontal;
            y += kbExtraVertical;
            z += Math.cos(yaw) * bonus * kbExtraHorizontal;
        }
        if (first || bonus > 0) {
            victim.setVelocity(new Vector(x, y, z));
        }
        knockbackTick.put(victim.getUniqueId(), Bukkit.getCurrentTick());
    }

    /** 1.8 rods: a hook that hits pushes the player away. Today's game only hooks them. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHook(ProjectileHitEvent event) {
        if (!enabled || !knockback || !hookKnockback || !(event.getEntity() instanceof FishHook hook)
                || !(event.getHitEntity() instanceof Player victim) || victim.equals(hook.getShooter()) || isImmune(victim)) {
            return;
        }
        Vector away = hook.getVelocity().setY(0);
        if (away.lengthSquared() < 1.0E-6) {
            return;
        }
        away.normalize().multiply(kbHorizontal);
        away.setY(Math.min(kbVerticalLimit, verticalSpeed(victim) / 2 + kbVertical));
        victim.setVelocity(away);
    }

    /**
     * Drops the game's own knockback for hits we already handled, and the push a blocked hit gives
     * the attacker (shields do that, 1.8 sword blocking did not).
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKnockback(EntityKnockbackEvent event) {
        if (!enabled || !(event.getEntity() instanceof Player player)) {
            return;
        }
        EntityKnockbackEvent.Cause cause = event.getCause();
        if (blocking && cause == EntityKnockbackEvent.Cause.SHIELD_BLOCK) {
            event.setCancelled(true);
        } else if (knockback && (cause == EntityKnockbackEvent.Cause.ENTITY_ATTACK
                || cause == EntityKnockbackEvent.Cause.DAMAGE || cause == EntityKnockbackEvent.Cause.SWEEP_ATTACK)) {
            Integer tick = knockbackTick.get(player.getUniqueId());
            if (tick != null && tick == Bukkit.getCurrentTick()) {
                event.setCancelled(true);
            }
        }
    }

    /** No fast saturation healing in 1.8; regenTick heals instead. */
    @EventHandler(ignoreCancelled = true)
    public void onRegen(EntityRegainHealthEvent event) {
        if (enabled && regen && event.getEntity() instanceof Player
                && event.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED) {
            event.setCancelled(true);
        }
    }

    private void regenTick() {
        if (!enabled || !regen) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
            if (player.isDead() || max == null || player.getFoodLevel() < 18 || player.getHealth() >= max.getValue()) {
                continue;
            }
            player.heal(1, EntityRegainHealthEvent.RegainReason.REGEN); // the others can cancel it
        }
    }

    /** Builders in creative keep theirs. */
    private boolean offhandBlocked(HumanEntity player) {
        return enabled && noOffhand && player.getGameMode() != GameMode.CREATIVE;
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (offhandBlocked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onOffhandClick(InventoryClickEvent event) {
        if (offhandBlocked(event.getWhoClicked()) && (event.getClick() == ClickType.SWAP_OFFHAND
                || (event.getClickedInventory() instanceof PlayerInventory && event.getSlot() == 40))) {
            event.setCancelled(true);
        }
    }
}
