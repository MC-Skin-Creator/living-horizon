package fr.clixmods.livinghorizon.client;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

/** What a copy needs to be drawn as its mob stood, since a copy never ticks. */
final class Puppets {
    private Puppets() {
    }

    /** Stands the copy where the mob was, facing its way, nothing left to interpolate. */
    static void still(Entity copy, Entity from) {
        copy.setPosition(from.posX, from.posY, from.posZ);
        copy.prevPosX = copy.lastTickPosX = from.posX;
        copy.prevPosY = copy.lastTickPosY = from.posY;
        copy.prevPosZ = copy.lastTickPosZ = from.posZ;
        copy.rotationYaw = copy.prevRotationYaw = from.rotationYaw;
        copy.rotationPitch = copy.prevRotationPitch = from.rotationPitch;
        copy.ticksExisted = Math.max(1, from.ticksExisted);
        if (copy instanceof EntityLivingBase && from instanceof EntityLivingBase) {
            EntityLivingBase to = (EntityLivingBase) copy, mob = (EntityLivingBase) from;
            to.renderYawOffset = to.prevRenderYawOffset = mob.renderYawOffset;
            to.rotationYawHead = to.prevRotationYawHead = mob.rotationYawHead;
            to.limbSwing = mob.limbSwing;
            to.limbSwingAmount = to.prevLimbSwingAmount = 0;
            to.hurtTime = 0;
            to.deathTime = 0;
        }
    }
}
