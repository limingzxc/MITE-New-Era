package com.github.limingzxc.mitenewera.item;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;

/** Operator-only diagnostic item grant; unavailable unless host fixtures are enabled. */
public final class HighDurabilitySampleCommand extends CommandBase {

    @Override
    public String getCommandName() {
        return "mne_sample";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/mne_sample [damage 0..2147483647] [aux 0..32767]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length > 2) throw new WrongUsageException(getCommandUsage(sender));
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        int damage = args.length > 0 ? parseIntBounded(sender, args[0], 0, Integer.MAX_VALUE) : 65535;
        int auxiliary = args.length > 1 ? parseIntBounded(sender, args[1], 0, Short.MAX_VALUE) : 7;
        ItemStack sample = HighDurabilityTestItems.sample()
            .createStack(1, auxiliary);
        sample.setItemDamage(damage);
        // Vanilla returns success and discards the input in creative mode when
        // every slot is occupied. This non-stackable fixture needs a real slot.
        if (player.inventory.getFirstEmptyStack() < 0) {
            throw new net.minecraft.command.CommandException("Inventory full; diagnostic item was not granted");
        }
        if (!player.inventory.addItemStackToInventory(sample)) {
            throw new net.minecraft.command.CommandException("Inventory full; diagnostic item was not granted");
        }
        player.inventoryContainer.detectAndSendChanges();
        sender.addChatMessage(new ChatComponentText("A02 diagnostic item: damage=" + damage + ", aux=" + auxiliary));
    }
}
