package com.example.autofarmer.commands;

import com.example.autofarmer.AutoFarmer;
import com.example.autofarmer.HarvesterItem;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.StringUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AutoFarmerCommand implements CommandExecutor, TabCompleter {

    private final AutoFarmer plugin;

    public AutoFarmerCommand(AutoFarmer plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("autofarmer.admin")) {
            send(sender, "no-permission-command");
            return true;
        }

        if (args.length == 0) { sendHelp(sender); return true; }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "give"   -> handleGive(sender, args);
            case "reload" -> handleReload(sender);
            default       -> sendHelp(sender);
        }
        return true;
    }

    private void handleGive(CommandSender sender, String[] args) {
        Player target;
        if (args.length >= 2) {
            target = Bukkit.getPlayer(args[1]);
            if (target == null) {
                send(sender, "player-not-found", "player", args[1]);
                return;
            }
        } else if (sender instanceof Player p) {
            target = p;
        } else {
            send(sender, "console-needs-player");
            return;
        }

        // With a full inventory, drop it at the player's feet instead of losing it
        for (ItemStack rest : target.getInventory().addItem(HarvesterItem.create(plugin)).values()) {
            target.getWorld().dropItem(target.getLocation(), rest);
        }
        send(target, "received");
        if (!target.equals(sender)) send(sender, "given", "player", target.getName());
    }

    private void handleReload(CommandSender sender) {
        plugin.reload();
        send(sender, "reloaded");
    }

    private void sendHelp(CommandSender sender) {
        send(sender, "help-title");
        send(sender, "help-give");
        send(sender, "help-reload");
    }

    private void send(CommandSender to, String key, Object... placeholders) {
        to.sendMessage(plugin.getSettings().message(key, placeholders));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        if (!sender.hasPermission("autofarmer.admin")) return completions;

        if (args.length == 1) {
            StringUtil.copyPartialMatches(args[0], List.of("give", "reload"), completions);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (StringUtil.startsWithIgnoreCase(p.getName(), args[1])) completions.add(p.getName());
            }
        }
        return completions;
    }
}
