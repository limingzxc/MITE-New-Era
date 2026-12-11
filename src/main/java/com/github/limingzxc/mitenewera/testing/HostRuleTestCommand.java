package com.github.limingzxc.mitenewera.testing;

import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;

/** Live host fixture. The command is registered only with -Dmitenewera.enableHostTests=true. */
public final class HostRuleTestCommand extends CommandBase {

    @Override
    public String getCommandName() {
        return "mne_test";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/mne_test";
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length != 0) {
            throw new net.minecraft.command.WrongUsageException(getCommandUsage(sender));
        }

        EntityPlayer player = sender instanceof EntityPlayer ? (EntityPlayer) sender : null;
        World world = sender.getEntityWorld();
        HostRuleTestRunner.Report report = HostRuleTestRunner.run(new HostTestContext(sender, world, player));
        if (report.getTotal() == 0) {
            sender.addChatMessage(new ChatComponentText("MNE host tests: FAILED (0 checks registered)"));
            return;
        }

        for (HostRuleTestRunner.Result result : report.getResults()) {
            String status = result.isPassed() ? "PASS" : "FAIL";
            String detail = result.isPassed() ? "" : ": " + result.getFailure();
            sender.addChatMessage(new ChatComponentText("[" + status + "] " + result.getId() + detail));
        }
        sender.addChatMessage(
            new ChatComponentText("MNE host tests: " + report.getPassed() + "/" + report.getTotal() + " passed"));
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args) {
        return null;
    }
}
