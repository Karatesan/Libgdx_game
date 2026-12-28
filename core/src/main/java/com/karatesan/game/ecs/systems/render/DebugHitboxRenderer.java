package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Stateless F3 debug overlay renderer for enemy capsules, player hurtboxes, aim sightlines,
 * and elevated projectile collision circles.
 */
final class DebugHitboxRenderer {

    private DebugHitboxRenderer() {}

    static void render(ShapeDrawer shapeDrawer, Array<Entity> uprightEntities, Array<Entity> elevatedEntities,
                       Entity cachedPlayerEntity, PlayerPoseResolver.ElevatedMuzzleState muzzle) {
        final float lineW = 1.25f;
        // Enemies: amber ground circle + green display-space vertical capsule
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            Entity e = uprightEntities.get(i);
            if (!Mappers.enemy.has(e)) continue;
            TransformComponent t = Mappers.transform.get(e);
            HitboxComponent hb = Mappers.hitbox.get(e);
            if (t == null || hb == null) continue;

            float eyDisp = IsoProjection.worldToDisplayY(t.y);
            shapeDrawer.setColor(1f, 0.72f, 0.16f, 0.70f);
            shapeDrawer.ellipse(t.x, eyDisp, hb.radius, hb.radius * IsoProjection.Y_SCALE, 0f, lineW);

            float bR = hb.bodyRadius > 0f ? hb.bodyRadius : hb.radius;
            float bMinZ = hb.bodyMinZ;
            float bMaxZ = hb.bodyMaxZ > hb.bodyMinZ ? hb.bodyMaxZ : hb.radius * 2f;
            float halfSpan = (bMaxZ - bMinZ) * 0.5f;
            float capInset = Math.min(bR, halfSpan);
            float capBotY = eyDisp + bMinZ + capInset;
            float capTopY = eyDisp + bMaxZ - capInset;

            shapeDrawer.setColor(0.22f, 1f, 0.42f, 0.85f);
            shapeDrawer.circle(t.x, capBotY, bR, lineW);
            if (capTopY > capBotY + 0.5f) {
                shapeDrawer.circle(t.x, capTopY, bR, lineW);
                shapeDrawer.line(t.x - bR, capBotY, t.x - bR, capTopY, lineW);
                shapeDrawer.line(t.x + bR, capBotY, t.x + bR, capTopY, lineW);
            }
        }

        // Player: cyan ground circle + compact torso hurtbox + white aim reference line
        if (cachedPlayerEntity != null) {
            TransformComponent pt = Mappers.transform.get(cachedPlayerEntity);
            HitboxComponent phb = Mappers.hitbox.get(cachedPlayerEntity);
            if (pt != null && phb != null) {
                SiegeProtocolComponent siege = Mappers.siegeProtocol.get(cachedPlayerEntity);
                boolean siegeDeployed = siege != null && siege.deployed;
                float pyDisp = IsoProjection.worldToDisplayY(pt.y);
                float hoverZ = IsoProjection.activeHoverZ(siegeDeployed);

                shapeDrawer.setColor(0.22f, 0.92f, 1f, 0.85f);
                shapeDrawer.ellipse(pt.x, pyDisp, phb.radius, phb.radius * IsoProjection.Y_SCALE, 0f, lineW);
                shapeDrawer.ellipse(pt.x, pyDisp + hoverZ, phb.radius, phb.radius * IsoProjection.Y_SCALE, 0f, lineW);
            }

            InputComponent input = Mappers.input.get(cachedPlayerEntity);
            if (muzzle != null && muzzle.valid && input != null && input.hasMouseDisp) {
                float mxDisp = muzzle.x;
                float myDisp = IsoProjection.worldToDisplayY(muzzle.y) + IsoProjection.WEAPON_HOVER_Z;
                shapeDrawer.setColor(1f, 1f, 1f, 0.45f);
                shapeDrawer.line(mxDisp, myDisp, input.mouseDispX, input.mouseDispY, 1.0f);
                shapeDrawer.setColor(1f, 1f, 1f, 0.90f);
                shapeDrawer.line(mxDisp - 4f, myDisp, mxDisp + 4f, myDisp, 1.2f);
                shapeDrawer.line(mxDisp, myDisp - 4f, mxDisp, myDisp + 4f, 1.2f);
                shapeDrawer.line(input.mouseDispX - 5f, input.mouseDispY, input.mouseDispX + 5f, input.mouseDispY, 1.2f);
                shapeDrawer.line(input.mouseDispX, input.mouseDispY - 5f, input.mouseDispX, input.mouseDispY + 5f, 1.2f);
            }
        }

        // Active player projectiles: magenta exact display collision circles
        shapeDrawer.setColor(1f, 0.22f, 0.88f, 0.90f);
        for (int i = 0, n = elevatedEntities.size; i < n; i++) {
            Entity e = elevatedEntities.get(i);
            BulletComponent bComp = Mappers.bullet.get(e);
            if (bComp == null) continue;
            TransformComponent bt = Mappers.transform.get(e);
            HitboxComponent bhb = Mappers.hitbox.get(e);
            if (bt == null || bhb == null) continue;
            float byDisp = IsoProjection.worldToDisplayY(bt.y) + bComp.spawnVisualZ;
            shapeDrawer.circle(bt.x, byDisp, Math.max(2f, bhb.radius), lineW);
        }
        shapeDrawer.setColor(Color.WHITE);
    }

}
