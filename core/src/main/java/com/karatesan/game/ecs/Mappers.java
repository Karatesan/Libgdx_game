package com.karatesan.game.ecs;

import com.badlogic.ashley.core.ComponentMapper;
import com.karatesan.game.ecs.components.combat.*;
import com.karatesan.game.ecs.components.combat.projectile.*;
import com.karatesan.game.ecs.components.economy.XpComponent;
import com.karatesan.game.ecs.components.combat.hit.ResolvedHitComponent;
import com.karatesan.game.ecs.components.stats.*;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.economy.LevelDataComponent;
import com.karatesan.game.ecs.components.economy.LootDropComponent;
import com.karatesan.game.ecs.components.economy.PullableComponent;
import com.karatesan.game.ecs.components.event.DeathEventComponent;
import com.karatesan.game.ecs.components.event.FatalDamageComponent;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.event.LevelUpComponent;
import com.karatesan.game.ecs.components.event.StatsRecalculationFlag;
import com.karatesan.game.ecs.components.perks.*;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.FloatingTextComponent;
import com.karatesan.game.ecs.components.render.VfxComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PlayerComponent;

public final class Mappers {

    private Mappers() {}

    // ── Common ──────────────────────────────────────────
    public static final ComponentMapper<TransformComponent> transform = ComponentMapper.getFor(
        TransformComponent.class);
    public static final ComponentMapper<VelocityComponent> velocity = ComponentMapper.getFor(VelocityComponent.class);
    public static final ComponentMapper<MovementComponent> movement = ComponentMapper.getFor(MovementComponent.class);
    public static final ComponentMapper<HealthComponent> health = ComponentMapper.getFor(HealthComponent.class);
    public static final ComponentMapper<HitboxComponent> hitbox = ComponentMapper.getFor(HitboxComponent.class);
    public static final ComponentMapper<VisualComponent> visual = ComponentMapper.getFor(VisualComponent.class);
    public static final ComponentMapper<VfxComponent> vfx = ComponentMapper.getFor(VfxComponent.class);
    public static final ComponentMapper<FloatingTextComponent> floatingText = ComponentMapper.getFor(
        FloatingTextComponent.class);
    public static final ComponentMapper<ContactDamageComponent> contactDamage = ComponentMapper.getFor(
        ContactDamageComponent.class);
    public static final ComponentMapper<LootDropComponent> lootDrop = ComponentMapper.getFor(LootDropComponent.class);
    public static final ComponentMapper<PullableComponent> pullable = ComponentMapper.getFor(PullableComponent.class);
    public static final ComponentMapper<OffensiveStatsComponent> offense = ComponentMapper.getFor(
        OffensiveStatsComponent.class);
    public static final ComponentMapper<DefenseStatsComponent> defense = ComponentMapper.getFor(
        DefenseStatsComponent.class);

    // ── Player ──────────────────────────────────────────
    public static final ComponentMapper<PlayerComponent> player = ComponentMapper.getFor(PlayerComponent.class);
    public static final ComponentMapper<InputComponent> input = ComponentMapper.getFor(InputComponent.class);
    public static final ComponentMapper<LevelDataComponent> level = ComponentMapper.getFor(LevelDataComponent.class);
    public static final ComponentMapper<UtilityStatsComponent> utility = ComponentMapper.getFor(
        UtilityStatsComponent.class);
    public static final ComponentMapper<PerkInventoryComponent> perks = ComponentMapper.getFor(
        PerkInventoryComponent.class);
    public static final ComponentMapper<LifeStealComponent> lifeSteal = ComponentMapper.getFor(
        LifeStealComponent.class);
    public static final ComponentMapper<LastStandComponent> lastStand = ComponentMapper.getFor(
        LastStandComponent.class);
    public static final ComponentMapper<RuntimeStatBuffsComponent> runtimeBuffs = ComponentMapper.getFor(
        RuntimeStatBuffsComponent.class);
    public static final ComponentMapper<CheatDeathComponent> cheatDeath = ComponentMapper.getFor(
        CheatDeathComponent.class);
    public static final ComponentMapper<ChainReactionComponent> chainReaction = ComponentMapper.getFor(
        ChainReactionComponent.class);
    public static final ComponentMapper<RampageComponent> rampage = ComponentMapper.getFor(
        RampageComponent.class);
    public static final ComponentMapper<OmegaProtocolComponent> omegaProtocol = ComponentMapper.getFor(
        OmegaProtocolComponent.class);
    public static final ComponentMapper<OverchargeComponent> overcharge = ComponentMapper.getFor(
        OverchargeComponent.class);
    public static final ComponentMapper<GravityWellComponent> gravityWell = ComponentMapper.getFor(
        GravityWellComponent.class);
    public static final ComponentMapper<CryoSingularityComponent> cryoSingularity = ComponentMapper.getFor(
        CryoSingularityComponent.class);
    public static final ComponentMapper<DeathBlossomComponent> deathBlossom = ComponentMapper.getFor(
        DeathBlossomComponent.class);
    public static final ComponentMapper<ShrapnelBurstComponent> shrapnelBurst = ComponentMapper.getFor(
        ShrapnelBurstComponent.class);
    public static final ComponentMapper<SoulHarvestComponent> soulHarvest = ComponentMapper.getFor(
        SoulHarvestComponent.class);
    public static final ComponentMapper<BulletTrailComponent> bulletTrail = ComponentMapper.getFor(
        BulletTrailComponent.class);
    public static final ComponentMapper<ReactiveArmorComponent> reactiveArmor = ComponentMapper.getFor(
        ReactiveArmorComponent.class);
    public static final ComponentMapper<AssassinsMarkComponent> assassinsMark = ComponentMapper.getFor(
        AssassinsMarkComponent.class);
    public static final ComponentMapper<LuckyStrikesComponent> luckyStrikes = ComponentMapper.getFor(
        LuckyStrikesComponent.class);
    public static final ComponentMapper<PainEngineComponent> painEngine = ComponentMapper.getFor(
        PainEngineComponent.class);
    public static final ComponentMapper<CryoShatterComponent> cryoShatter = ComponentMapper.getFor(
        CryoShatterComponent.class);
    public static final ComponentMapper<StaticOverloadComponent> staticOverload = ComponentMapper.getFor(
        StaticOverloadComponent.class);
    public static final ComponentMapper<SiegeProtocolComponent> siegeProtocol = ComponentMapper.getFor(
        SiegeProtocolComponent.class);
    public static final ComponentMapper<ShrapnelCarapaceComponent> shrapnelCarapace = ComponentMapper.getFor(
        ShrapnelCarapaceComponent.class);
    public static final ComponentMapper<JuggernautComponent> juggernaut = ComponentMapper.getFor(
        JuggernautComponent.class);


    // ── Weapon ──────────────────────────────────────────
    public static final ComponentMapper<WeaponComponent> weapon = ComponentMapper.getFor(WeaponComponent.class);
    public static final ComponentMapper<WeaponStateComponent> weaponState = ComponentMapper.getFor(
        WeaponStateComponent.class);
    public static final ComponentMapper<ProjectileTemplateComponent> template = ComponentMapper.getFor(
        ProjectileTemplateComponent.class);

    // ── Projectile ──────────────────────────────────────
    public static final ComponentMapper<BulletComponent> bullet = ComponentMapper.getFor(BulletComponent.class);
    public static final ComponentMapper<DamagePayloadComponent> damage = ComponentMapper.getFor(
        DamagePayloadComponent.class);
    public static final ComponentMapper<PierceStampComponent> pierce = ComponentMapper.getFor(
        PierceStampComponent.class);
    public static final ComponentMapper<RicochetStampComponent> ricochet = ComponentMapper.getFor(
        RicochetStampComponent.class);
    public static final ComponentMapper<ProjectileHitHistoryComponent> hitHistory = ComponentMapper.getFor(
        ProjectileHitHistoryComponent.class);
    public static final ComponentMapper<ExplosionStampComponent> explosionStamp = ComponentMapper.getFor(
        ExplosionStampComponent.class);
    public static final ComponentMapper<ExplosionComponent> explosionTag = ComponentMapper.getFor(
        ExplosionComponent.class);
    public static final ComponentMapper<HomingComponent> homing = ComponentMapper.getFor(HomingComponent.class);
    public static final ComponentMapper<TrailEmitterComponent> trailEmitter = ComponentMapper.getFor(
        TrailEmitterComponent.class);
    public static final ComponentMapper<TrailSegmentComponent> trailSegment = ComponentMapper.getFor(
        TrailSegmentComponent.class);
    public static final ComponentMapper<PendingRemovalComponent> pendingRemoval = ComponentMapper.getFor(
        PendingRemovalComponent.class);
    public static final ComponentMapper<ProximityMineComponent> proximityMine = ComponentMapper.getFor(
        ProximityMineComponent.class);
    public static final ComponentMapper<AnomalyZoneComponent> anomalyZone = ComponentMapper.getFor(
        AnomalyZoneComponent.class);
    public static final ComponentMapper<EnemyProjectileComponent> enemyProjectile = ComponentMapper.getFor(
        EnemyProjectileComponent.class);
    public static final ComponentMapper<DelayedBoilerBlastComponent> delayedBoilerBlast = ComponentMapper.getFor(
        DelayedBoilerBlastComponent.class);

    // ── Enemy ───────────────────────────────────────────
    public static final ComponentMapper<EnemyComponent> enemy = ComponentMapper.getFor(EnemyComponent.class);

    // ── Core ────────────────────────────────────────────
    public static final ComponentMapper<SessionComponent> session = ComponentMapper.getFor(SessionComponent.class);
    public static final ComponentMapper<RunStatsComponent> runStats = ComponentMapper.getFor(RunStatsComponent.class);
    public static final ComponentMapper<LifeTimeComponent> lifeTime = ComponentMapper.getFor(LifeTimeComponent.class);

    // ── Flags ───────────────────────────────────────────
    public static final ComponentMapper<LevelUpComponent> levelUp = ComponentMapper.getFor(LevelUpComponent.class);
    public static final ComponentMapper<FatalDamageComponent> fatalDamage = ComponentMapper.getFor(
        FatalDamageComponent.class);
    public static final ComponentMapper<InvincibilityComponent> invincibility = ComponentMapper.getFor(
        InvincibilityComponent.class);
    public static final ComponentMapper<StatsRecalculationFlag> recalcFlag = ComponentMapper.getFor(
        StatsRecalculationFlag.class);
    public static final ComponentMapper<PerkChoiceComponent> perkChoice = ComponentMapper.getFor(
        PerkChoiceComponent.class);
    public static final ComponentMapper<ResolvedHitComponent> resolvedHit = ComponentMapper.getFor(
        ResolvedHitComponent.class);

    // ── XP ───────────────────────────────────────────
    public static final ComponentMapper<XpComponent> xp = ComponentMapper.getFor(XpComponent.class);

    // ── Events ───────────────────────────────────────────
    public static final ComponentMapper<HitEventComponent> hitEvent = ComponentMapper.getFor(HitEventComponent.class);
    public static final ComponentMapper<DeathEventComponent> deathEvent = ComponentMapper.getFor(
        DeathEventComponent.class);

}
