package com.github.limingzxc.mitenewera.player.effect;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.DamageSource;

import com.github.limingzxc.mitenewera.player.action.MovementCostBridge;
import com.github.limingzxc.mitenewera.player.effect.StatusEffectRules.Effect;
import com.github.limingzxc.mitenewera.player.effect.StatusEffectRules.Tick;
import com.github.limingzxc.mitenewera.player.effect.StatusEffectRules.Type;

/** SURV-049/050. A handled effect suppresses the host action even on ticks without a request. */
public final class PlayerEffectTicks {

    private PlayerEffectTicks() {}

    public static boolean handle(EntityPlayer player, Potion potion, int duration, int amplifier) {
        Type type;
        if (potion == Potion.poison) type = Type.POISON;
        else if (potion == Potion.wither) type = Type.WITHER;
        else if (potion == Potion.regeneration) type = Type.REGENERATION;
        else if (potion == Potion.hunger) type = Type.HUNGER;
        else return false;

        if (player.worldObj.isRemote || !player.isEntityAlive()) return true;
        boolean wounded = type == Type.REGENERATION && player.getHealth() < player.getMaxHealth();
        Tick tick = StatusEffectRules.advance(new Effect(type, amplifier, duration), wounded, true);
        switch (tick.getAction()) {
            case POISON_DAMAGE:
                player.attackEntityFrom(DamageSource.magic, tick.getAmount());
                break;
            case WITHER_DAMAGE:
                player.attackEntityFrom(DamageSource.wither, tick.getAmount());
                break;
            case HEAL:
                player.heal(tick.getAmount());
                break;
            case ADD_HUNGER:
                MovementCostBridge.chargeHunger(player, tick.getAmount());
                break;
            case NONE:
                break;
        }
        return true;
    }
}
