package io.github.ytmine01.paintdeco;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;

public final class PaintDecoPlugin extends JavaPlugin {
    private ImageRegistry imageRegistry;
    private OwnerStore ownerStore;

    @Override
    public void onEnable() {
        try {
            getDataFolder().mkdirs();
            imageRegistry = new ImageRegistry(this);
            ownerStore = new OwnerStore(this);
            ownerStore.load();
            imageRegistry.reload();
            getLogger().info("PaintDeco enabled. Registered images: " + imageRegistry.size());
        } catch (Exception exception) {
            getLogger().severe("PaintDeco could not initialize safely: " + exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("paintdeco")) return false;
        if (!sender.hasPermission("paintdeco.command")) {
            sender.sendMessage("§cYou do not have permission to use this command.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sender.sendMessage("§ePaintDeco §7/paintdeco reload [images] | owner unassigned");
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            try {
                if (args.length > 1 && args[1].equalsIgnoreCase("images")) {
                    imageRegistry.reload();
                    sender.sendMessage("§aImage index reloaded. Registered: " + imageRegistry.size());
                } else {
                    ownerStore.load();
                    imageRegistry.reload();
                    sender.sendMessage("§aPaintDeco data and images reloaded.");
                }
            } catch (Exception exception) {
                sender.sendMessage("§cReload failed: " + exception.getMessage());
                getLogger().severe("Reload failed: " + exception.getMessage());
            }
            return true;
        }
        if (args[0].equalsIgnoreCase("owner") && args.length == 2 && args[1].equalsIgnoreCase("unassigned")) {
            for (String image : imageRegistry.unassigned(ownerStore)) sender.sendMessage("§7- " + image);
            return true;
        }
        sender.sendMessage("§eUsage: /paintdeco reload [images] | /paintdeco owner unassigned");
        return true;
    }

    ImageRegistry images() { return imageRegistry; }
    OwnerStore owners() { return ownerStore; }
}
