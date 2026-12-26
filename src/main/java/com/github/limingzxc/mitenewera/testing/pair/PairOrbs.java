package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

/** PC-021. Keep the natural drops together and within tracking range across a real restart. */
final class PairOrbs {

    private static final int X = 24, Y = 96, Z = 8;

    private PairOrbs() {}

    static void prepare(EntityPlayerMP a) {
        if (total(a) != 0) throw new AssertionError("Unexpected XP before death");
        World world = a.worldObj;
        for (int x = X - 1; x <= X + 1; x++) {
            for (int z = Z - 1; z <= Z + 1; z++) {
                for (int y = Y - 1; y <= Y + 2; y++) {
                    if (!world.isAirBlock(x, y, z)) throw new AssertionError("Occupied XP chamber");
                    if (x == X && z == Z && (y == Y || y == Y + 1)) continue;
                    if (!world.setBlock(x, y, z, Blocks.stone)) throw new AssertionError("Missing XP chamber wall");
                }
            }
        }
        enter(a);
    }

    static void enter(EntityPlayerMP player) {
        player.playerNetServerHandler.setPlayerLocation(X + .5, Y, Z + .5, 0, 0);
    }

    static void standBack(EntityPlayerMP player) {
        player.playerNetServerHandler.setPlayerLocation(7.5, 64, 10.5, 0, 0);
    }

    static int total(EntityPlayer player) {
        int amount = 0;
        for (Object entity : player.worldObj.loadedEntityList) {
            if (!(entity instanceof EntityXPOrb)) continue;
            EntityXPOrb orb = (EntityXPOrb) entity;
            if (orb.isDead) continue;
            if (orb.getXpValue() <= 0) throw new AssertionError("Nonpositive XP orb");
            if (!player.worldObj.isRemote && (!"MNEA".equals(
                orb.getEntityData()
                    .getString("mitenewera.deathOwner"))
                || orb.xpOrbAge < -18000
                || orb.xpOrbAge >= 0)) throw new AssertionError("Bad owner or age");
            amount += orb.getXpValue();
        }
        return amount;
    }

    static String checkRejection(EntityPlayerMP b) {
        requireTotal(b, 6);
        StringBuilder details = new StringBuilder();
        for (Object entity : b.worldObj.loadedEntityList) {
            if (!(entity instanceof EntityXPOrb)) continue;
            EntityXPOrb orb = (EntityXPOrb) entity;
            if (orb.isDead) continue;
            if (b.xpCooldown != 0 || orb.field_70532_c != 0
                || !b.canEntityBeSeen(orb)
                || !b.boundingBox.expand(1, .5, 1)
                    .intersectsWith(orb.boundingBox)) {
                throw new AssertionError("Unreachable XP orb " + orb);
            }
            orb.onCollideWithPlayer(b);
            if (orb.isDead || b.xpCooldown != 0 || !PairState.matches(b, false, PairState.Life.INITIAL)) {
                throw new AssertionError("Non-owner received XP");
            }
            details.append(" MNEA value=")
                .append(orb.getXpValue())
                .append(" age=")
                .append(orb.xpOrbAge);
        }
        requireTotal(b, 6);
        return "B refused" + details;
    }

    static void requireTotal(EntityPlayer player, int expected) {
        int amount = total(player);
        if (amount != expected) throw new AssertionError("Expected XP " + expected + ", got " + amount);
    }
}
