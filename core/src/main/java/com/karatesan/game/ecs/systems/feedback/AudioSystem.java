package com.karatesan.game.ecs.systems.feedback;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.MusicController;
import com.karatesan.game.audio.SoundConfig;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.combat.projectile.TrailSegmentComponent;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.perks.LastStandComponent;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.ecs.utility.State;

/**
 * Client-only non-pausable system that ticks the audio scheduler, updates spatial listener position,
 * toggles mute with {@code M}, declaratively syncs continuous weapon loops, and drives player footsteps.
 */
public class AudioSystem extends EntitySystem {

    private static final float FOOTSTEP_MIN_SPEED = 20f;

    private final GameContext context;
    private final OrthographicCamera camera;
    private final Viewport viewport;
    private float footstepAccum = 0f;
    private boolean wasMinigunFiring = false;
    private State lastMusicState = null;
    private long lastMuteFrameId = -1L;
    private ImmutableArray<Entity> trailSegments;

    public AudioSystem(GameContext context, OrthographicCamera camera, Viewport viewport) {
        this.context = context;
        this.camera = camera;
        this.viewport = viewport;
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        trailSegments = engine.getEntitiesFor(Family.all(TrailSegmentComponent.class)
            .exclude(PendingRemovalComponent.class).get());
    }

    @Override
    public void removedFromEngine(Engine engine) {
        trailSegments = null;
        wasMinigunFiring = false;
        lastMusicState = null;
        if (context != null) {
            context.getAudio().stopAllLoops();
            context.getAudio().getMusic().stop(0f);
        }
        super.removedFromEngine(engine);
    }

    @Override
    public void update(float deltaTime) {
        AudioService audio = context.getAudio();

        if (Gdx.input != null && Gdx.input.isKeyJustPressed(Input.Keys.M)) {
            long frameId = Gdx.graphics != null ? Gdx.graphics.getFrameId() : -1L;
            if (frameId < 0L || frameId != lastMuteFrameId) {
                lastMuteFrameId = frameId;
                audio.toggleMute();
            }
        }

        if (camera != null && viewport != null) {
            float halfViewWidth = viewport.getWorldWidth() * camera.zoom * 0.5f;
            audio.setListenerPosition(camera.position.x, camera.position.y, halfViewWidth);
        }

        audio.update(deltaTime);

        Entity sessionEntity = context.getSession();
        Entity player = context.getPlayer();
        SessionComponent session = sessionEntity != null ? Mappers.session.get(sessionEntity) : null;
        syncMusic(audio, session);
        if (session == null || player == null || session.currentState != State.PLAYING) {
            boolean inLevelUp = session != null && session.currentState == State.LEVEL_UP;
            audio.stopCue(SoundCue.MINIGUN_FIRE_TAIL);
            audio.syncLoop(SoundCue.MINIGUN_FIRE_LOOP, false, 0f, 1f);
            audio.syncLoop(SoundCue.RAILGUN_CHARGE_LOOP, false, 0f, 1f);
            audio.syncLoop(SoundCue.MINIGUN_OVERHEAT_LOOP, false, 0f, 1f);
            audio.syncLoop(SoundCue.PERK_LAST_STAND_LOOP, false, 0f, 1f);
            audio.syncLoop(SoundCue.PERK_OMEGA_REACTOR_LOOP, false, 0f, 1f);
            audio.syncLoop(SoundCue.PERK_BULLET_TRAIL_BURN_LOOP, false, 0f, 1f);
            audio.syncLoop(SoundCue.OFFERING_TICKING_LOOP, inLevelUp, 0f, 1f);
            wasMinigunFiring = false;
            footstepAccum = 0f;
            return;
        }

        audio.syncLoop(SoundCue.OFFERING_TICKING_LOOP, false, 0f, 1f);

        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        boolean deployed = siege != null && siege.deployed;

        WeaponStateComponent ws = Mappers.weaponState.get(player);
        WeaponComponent wpn = Mappers.weapon.get(player);
        ProjectileTemplateComponent tpl = Mappers.template.get(player);
        boolean hasAmmo = wpn == null || wpn.maxAmmo <= 0 || (ws != null && ws.currentAmmo > 0);
        boolean minigunFiring = !deployed
            && tpl != null && tpl.weaponVisual == WeaponVisualType.MINIGUN
            && ws != null && ws.isShooting && !ws.overheated && hasAmmo;
        float minigunPitchProgress = ws != null
            ? (ws.inRedline ? 1f : MathUtils.clamp(ws.barrelHeat * 0.6f, 0f, 0.5f))
            : 0f;
        if (!wasMinigunFiring && minigunFiring) {
            audio.stopCue(SoundCue.MINIGUN_FIRE_TAIL);
        }
        audio.syncLoop(SoundCue.MINIGUN_FIRE_LOOP, minigunFiring, minigunPitchProgress, 1f);
        if (wasMinigunFiring && !minigunFiring) {
            audio.play(SoundCue.MINIGUN_FIRE_TAIL);
        }
        wasMinigunFiring = minigunFiring;

        audio.syncLoop(SoundCue.RAILGUN_CHARGE_LOOP, ws != null && ws.isCharging, ws != null ? ws.chargeProgress : 0f, 1f);
        audio.syncLoop(SoundCue.MINIGUN_OVERHEAT_LOOP, ws != null && ws.overheated, 0f, 1f);

        LastStandComponent ls = Mappers.lastStand.get(player);
        audio.syncLoop(SoundCue.PERK_LAST_STAND_LOOP, ls != null && ls.isActive, 0f, 1f);

        OmegaProtocolComponent omega = Mappers.omegaProtocol.get(player);
        boolean reactorActive = omega != null && omega.active && omega.currentMode == OmegaProtocolComponent.OmegaMode.REACTOR;
        audio.syncLoop(SoundCue.PERK_OMEGA_REACTOR_LOOP, reactorActive, 0f, 1f);

        boolean trailActive = trailSegments != null && trailSegments.size() > 0;
        audio.syncLoop(SoundCue.PERK_BULLET_TRAIL_BURN_LOOP, trailActive, 0f, 1f);

        float footstepDistance = audio.getFootstepDistance();

        VelocityComponent vel = Mappers.velocity.get(player);
        if (vel != null && !deployed) {
            float speed = (float) Math.sqrt(vel.x * vel.x + vel.y * vel.y);
            if (speed > FOOTSTEP_MIN_SPEED) {
                footstepAccum += speed * deltaTime;
                if (footstepAccum >= footstepDistance) {
                    footstepAccum %= footstepDistance;
                    audio.play(SoundCue.PLAYER_STEP);
                }
            } else {
                footstepAccum = footstepDistance * 0.5f;
            }
        } else {
            footstepAccum = 0f;
        }
    }

    private void syncMusic(AudioService audio, SessionComponent session) {
        State currentState = session != null ? session.currentState : null;
        if (currentState == lastMusicState) return;
        lastMusicState = currentState;

        MusicController music = audio.getMusic();
        SoundConfig.MusicSettings ms = audio.getMusicSettings();
        if (music == null || ms == null) {
            return;
        }
        boolean hasPlaylist = ms.gameplayTracks != null && ms.gameplayTracks.size > 0;
        boolean hasTrack = ms.gameplayTrack != null && !ms.gameplayTrack.isEmpty();
        if (!hasPlaylist && !hasTrack) {
            return;
        }

        if (currentState == State.PLAYING) {
            music.setTrackVolume(ms.gameplayVolume);
            music.setDucking(1f);
            if (hasPlaylist) {
                music.playPlaylist(ms.gameplayTracks, ms.fadeInSeconds);
            } else {
                music.playTrack(ms.gameplayTrack, true, ms.fadeInSeconds);
            }
        } else if (currentState == State.LEVEL_UP) {
            music.setDucking(ms.levelUpDuck);
        } else if (currentState == State.GAME_OVER) {
            music.stop(ms.gameOverFadeSeconds);
        } else {
            music.stop(0f);
        }
    }
}
